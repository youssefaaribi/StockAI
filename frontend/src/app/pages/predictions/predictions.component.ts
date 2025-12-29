import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../components/navbar/navbar.component';
import { AIService } from '../../services/ai.service';
import { PredictionResult, AnomalyResult, OptimizationResult, ReorderSuggestion } from '../../models';

@Component({
  selector: 'app-predictions',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  templateUrl: './predictions.component.html',
  styleUrl: './predictions.component.css'
})
export class PredictionsComponent implements OnInit {
  activeTab = 'predictions';
  loading = true;
  error = '';

  predictions: PredictionResult[] = [];
  anomalies: AnomalyResult[] = [];
  optimizations: OptimizationResult[] = [];
  reorderSuggestions: ReorderSuggestion[] = [];

  predictionDays = 30;

  constructor(private aiService: AIService) {}

  ngOnInit(): void {
    this.loadPredictions();
  }

  setTab(tab: string): void {
    this.activeTab = tab;
    switch (tab) {
      case 'predictions': this.loadPredictions(); break;
      case 'anomalies': this.loadAnomalies(); break;
      case 'optimization': this.loadOptimizations(); break;
      case 'reorder': this.loadReorderSuggestions(); break;
    }
  }

  loadPredictions(): void {
    this.loading = true;
    this.error = '';
    this.aiService.getAllPredictions(this.predictionDays).subscribe({
      next: (data) => { this.predictions = data; this.loading = false; },
      error: () => { this.error = 'Erreur lors du chargement des predictions'; this.loading = false; }
    });
  }

  loadAnomalies(): void {
    this.loading = true;
    this.error = '';
    this.aiService.detectAnomalies().subscribe({
      next: (data) => { this.anomalies = data; this.loading = false; },
      error: () => { this.error = 'Erreur lors du chargement des anomalies'; this.loading = false; }
    });
  }

  loadOptimizations(): void {
    this.loading = true;
    this.error = '';
    this.aiService.getAllOptimizations().subscribe({
      next: (data) => { this.optimizations = data; this.loading = false; },
      error: () => { this.error = 'Erreur lors du chargement des optimisations'; this.loading = false; }
    });
  }

  loadReorderSuggestions(): void {
    this.loading = true;
    this.error = '';
    this.aiService.getReorderSuggestions().subscribe({
      next: (data) => { this.reorderSuggestions = data; this.loading = false; },
      error: () => { this.error = 'Erreur lors du chargement des suggestions'; this.loading = false; }
    });
  }

  getRiskClass(risk: string): string {
    switch (risk?.toUpperCase()) {
      case 'HIGH': case 'CRITICAL': return 'risk-high';
      case 'MEDIUM': return 'risk-medium';
      default: return 'risk-low';
    }
  }

  formatCurrency(value: number): string {
    return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(value);
  }

  formatDate(date: string): string {
    if (!date) return '-';
    return new Date(date).toLocaleDateString('fr-FR');
  }
}
