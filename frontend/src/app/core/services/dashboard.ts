import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface DashboardSummary {
  totalVagas: number;
  totalCandidaturas: number;
  robotRunning: boolean;
  currentStep: string;
  timestamp: string;
}

export interface RobotStatus {
  running: boolean;
  executionId: string | null;
  userId: string | null;
  startedAt: string | null;
  finishedAt: string | null;
  vagasCapturadas: number;
  candidaturasEnviadas: number;
  currentStep: string;
  lastError: string | null;
}

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  getSummary(): Observable<DashboardSummary> {
    return this.http.get<DashboardSummary>('/api/dashboard/summary');
  }

  executarRobo(): Observable<RobotStatus> {
    return this.http.post<RobotStatus>('/api/robot/executar', {});
  }

  getRobotStatus(): Observable<RobotStatus> {
    return this.http.get<RobotStatus>('/api/robot/status');
  }
}
