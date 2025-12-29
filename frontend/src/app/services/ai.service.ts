import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { PredictionResult, AnomalyResult, OptimizationResult, ReorderSuggestion } from '../models';

@Injectable({
  providedIn: 'root'
})
export class AIService {
  private readonly API_URL = 'http://localhost:8080/api/ai';

  constructor(private http: HttpClient) {}

  getPrediction(productId: number, days: number = 30): Observable<PredictionResult> {
    return this.http.get<PredictionResult>(`${this.API_URL}/predictions/${productId}?days=${days}`);
  }

  getAllPredictions(days: number = 30): Observable<PredictionResult[]> {
    return this.http.get<PredictionResult[]>(`${this.API_URL}/predictions?days=${days}`);
  }

  detectAnomalies(): Observable<AnomalyResult[]> {
    return this.http.get<AnomalyResult[]>(`${this.API_URL}/anomalies`);
  }

  getOptimization(productId: number): Observable<OptimizationResult> {
    return this.http.get<OptimizationResult>(`${this.API_URL}/optimize/${productId}`);
  }

  getAllOptimizations(): Observable<OptimizationResult[]> {
    return this.http.get<OptimizationResult[]>(`${this.API_URL}/optimize`);
  }

  getReorderSuggestions(): Observable<ReorderSuggestion[]> {
    return this.http.get<ReorderSuggestion[]>(`${this.API_URL}/reorder-suggestions`);
  }
}
