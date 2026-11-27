import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, DestroyRef, ViewChild, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginator, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { Router } from '@angular/router';
import { debounceTime, distinctUntilChanged, finalize } from 'rxjs';
import { Vaga, VagaFiltro, VagaStatus } from '../../core/models/vaga.model';
import { VagaService } from '../../core/services/vaga';

const TAMANHO_PAGINA_PADRAO = 10;

@Component({
  selector: 'app-vagas',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    MatTableModule,
    MatPaginatorModule,
    MatSortModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatCardModule,
  ],
  templateUrl: './vagas.html',
  styleUrl: './vagas.scss',
})
export class Vagas implements AfterViewInit {
  private readonly vagaService = inject(VagaService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly displayedColumns = [
    'titulo',
    'empresa',
    'localizacao',
    'salario',
    'status',
    'dataCaptura',
    'acoes',
  ];

  readonly dataSource = new MatTableDataSource<Vaga>([]);
  readonly total = signal(0);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  readonly filtroTitulo = new FormControl('', { nonNullable: true });
  readonly filtroStatus = new FormControl<VagaStatus | ''>('', { nonNullable: true });

  @ViewChild(MatPaginator) paginator?: MatPaginator;
  @ViewChild(MatSort) sort?: MatSort;

  constructor() {
    // Busca automática enquanto digita (sem precisar clicar em "Filtrar")
    this.filtroTitulo.valueChanges
      .pipe(debounceTime(400), distinctUntilChanged(), takeUntilDestroyed())
      .subscribe(() => this.aplicarFiltros());
  }

  ngAfterViewInit(): void {
    this.paginator?.page
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((event: PageEvent) => this.carregar(event.pageIndex, event.pageSize));

    this.sort?.sortChange
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        if (this.paginator) {
          this.paginator.pageIndex = 0;
        }
        this.carregar(0, this.paginator?.pageSize ?? TAMANHO_PAGINA_PADRAO);
      });

    this.carregar(0, TAMANHO_PAGINA_PADRAO);
  }

  aplicarFiltros(): void {
    if (this.paginator) {
      this.paginator.pageIndex = 0;
    }
    this.carregar(0, this.paginator?.pageSize ?? TAMANHO_PAGINA_PADRAO);
  }

  limparFiltros(): void {
    this.filtroTitulo.setValue('');
    this.filtroStatus.setValue('');
    this.aplicarFiltros();
  }

  recarregar(): void {
    this.carregar(
      this.paginator?.pageIndex ?? 0,
      this.paginator?.pageSize ?? TAMANHO_PAGINA_PADRAO,
    );
  }

  voltarDashboard(): void {
    this.router.navigate(['/dashboard']);
  }

  badgeClass(status: VagaStatus): string {
    switch (status) {
      case 'CANDIDATADA':
        return 'badge--sucesso';
      case 'PENDENTE':
        return 'badge--aviso';
      case 'ERRO':
        return 'badge--erro';
      default:
        return 'badge--neutro';
    }
  }

  abrirVaga(vaga: Vaga): void {
    if (vaga.url) {
      window.open(vaga.url, '_blank', 'noopener');
    }
  }

  private carregar(page: number, size: number): void {
    this.loading.set(true);
    this.error.set(null);

    const direction: 'asc' | 'desc' = this.sort?.direction === 'asc' ? 'asc' : 'desc';
    const filtro: VagaFiltro = {
      page,
      size,
      sortBy: this.sort?.active || 'dataCaptura',
      direction,
      status: this.filtroStatus.value || undefined,
      titulo: this.filtroTitulo.value || undefined,
    };

    this.vagaService
      .listar(filtro)
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (pagina) => {
          this.dataSource.data = pagina.content;
          this.total.set(pagina.totalElements);
        },
        error: (error: HttpErrorResponse) => {
          this.error.set(
            (error.error as { message?: string } | null)?.message ??
              'Não foi possível carregar as vagas.',
          );
        },
      });
  }
}
