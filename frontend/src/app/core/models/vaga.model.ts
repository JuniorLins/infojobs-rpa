export type VagaStatus = 'PENDENTE' | 'PROCESSADA' | 'CANDIDATADA' | 'ERRO';

export interface Vaga {
  id: string;
  titulo: string;
  empresa: string;
  localizacao: string | null;
  salario: string | null;
  status: VagaStatus;
  url: string;
  dataPublicacao: string | null;
  dataCaptura: string;
  candidaturaRealizada: boolean;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface VagaFiltro {
  page: number;
  size: number;
  sortBy: string;
  direction: 'asc' | 'desc';
  status?: VagaStatus | '';
  titulo?: string;
}
