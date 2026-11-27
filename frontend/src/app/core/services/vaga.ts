import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { PageResponse, Vaga, VagaFiltro } from '../models/vaga.model';

/**
 * Listagem de vagas.
 *
 * Correção importante: a versão anterior chamava GET /api (sem /vagas),
 * porque `apiUrl` era usado direto na URL. Aqui o endpoint é explícito.
 */
@Injectable({ providedIn: 'root' })
export class VagaService {
  private readonly http = inject(HttpClient);

  private readonly endpoint = '/api/vagas';

  listar(filtro: VagaFiltro): Observable<PageResponse<Vaga>> {
    let params = new HttpParams()
      .set('page', String(filtro.page))
      .set('size', String(filtro.size))
      .set('sortBy', filtro.sortBy)
      .set('direction', filtro.direction);

    if (filtro.status) {
      params = params.set('status', filtro.status);
    }
    if (filtro.titulo?.trim()) {
      params = params.set('titulo', filtro.titulo.trim());
    }

    return this.http.get<PageResponse<Vaga>>(this.endpoint, { params });
  }
}
