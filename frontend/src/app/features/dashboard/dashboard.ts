import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { catchError, finalize, of, switchMap, timer } from 'rxjs';
import { AuthService } from '../../core/services/auth';
import { DashboardService, DashboardSummary } from '../../core/services/dashboard';

@Component({
  selector: 'app-dashboard',
  imports: [MatCardModule, MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {
  private readonly dashboardService = inject(DashboardService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly summary = signal<DashboardSummary | null>(null);
  readonly loading = signal(true);
  readonly starting = signal(false);
  readonly error = signal<string | null>(null);

  readonly userName = computed(
    () => this.authService.currentUser()?.name ?? this.authService.currentUser()?.email ?? 'Usuário',
  );
  readonly robotRunning = computed(() => this.summary()?.robotRunning ?? false);
  readonly currentStep = computed(() => this.summary()?.currentStep ?? 'OCIOSO');
  readonly canStart = computed(() => !this.robotRunning() && !this.starting());

  constructor() {
    // Atualiza a cada 5s: o robô roda em background no servidor, então o
    // painel precisa refletir o estado real sem o usuário recarregar a página.
    timer(0, 5000)
      .pipe(
        switchMap(() => this.dashboardService.getSummary().pipe(catchError(() => of(null)))),
        takeUntilDestroyed(),
      )
      .subscribe((summary) => {
        if (summary) {
          this.summary.set(summary);
          this.loading.set(false);
        }
      });
  }

  iniciarRobo(): void {
    if (!this.canStart()) {
      return;
    }

    this.starting.set(true);
    this.error.set(null);

    this.dashboardService
      .executarRobo()
      .pipe(finalize(() => this.starting.set(false)))
      .subscribe({
        error: (error: HttpErrorResponse) => this.error.set(this.mensagemDeErro(error)),
      });
  }

  irParaVagas(): void {
    this.router.navigate(['/vagas']);
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  private mensagemDeErro(error: HttpErrorResponse): string {
    if (error.status === 409) {
      return 'O robô já está em execução. Aguarde o término.';
    }
    const detalhe = (error.error as { message?: string } | null)?.message;
    return detalhe ?? 'Não foi possível iniciar o robô.';
  }
}
