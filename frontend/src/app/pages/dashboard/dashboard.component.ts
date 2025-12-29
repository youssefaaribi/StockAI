import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { NavbarComponent } from '../../components/navbar/navbar.component';
import { StatsCardComponent } from '../../components/stats-card/stats-card.component';
import { DashboardService } from '../../services/dashboard.service';
import { DashboardStats } from '../../models';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, NavbarComponent, StatsCardComponent],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.css'
})
export class DashboardComponent implements OnInit {
  stats: DashboardStats | null = null;
  loading = true;
  error = '';

  constructor(private dashboardService: DashboardService) {}

  ngOnInit(): void {
    this.loadStats();
  }

  loadStats(): void {
    this.loading = true;
    this.dashboardService.getStats().subscribe({
      next: (data) => {
        this.stats = data;
        this.loading = false;
      },
      error: (err) => {
        this.error = 'Erreur lors du chargement des statistiques';
        this.loading = false;
        console.error(err);
      }
    });
  }

  formatCurrency(value: number): string {
    return new Intl.NumberFormat('fr-FR', {
      style: 'currency',
      currency: 'EUR'
    }).format(value);
  }

  getCategoryChartData(): { name: string; value: number; color: string }[] {
    if (!this.stats?.productsByCategory) return [];
    const colors = ['#3498db', '#2ecc71', '#e74c3c', '#f39c12', '#9b59b6', '#1abc9c'];
    return Object.entries(this.stats.productsByCategory).map(([name, value], index) => ({
      name,
      value,
      color: colors[index % colors.length]
    }));
  }

  getMovementChartData(): { name: string; value: number; color: string }[] {
    if (!this.stats?.movementsByType) return [];
    const colorMap: { [key: string]: string } = {
      'IN': '#2ecc71',
      'OUT': '#e74c3c',
      'ADJUSTMENT': '#f39c12',
      'TRANSFER': '#3498db',
      'RETURN': '#9b59b6',
      'DAMAGE': '#e67e22',
      'EXPIRED': '#95a5a6'
    };
    return Object.entries(this.stats.movementsByType).map(([name, value]) => ({
      name,
      value,
      color: colorMap[name] || '#7f8c8d'
    }));
  }

  getSeverityClass(severity: string): string {
    switch (severity.toUpperCase()) {
      case 'CRITICAL': return 'severity-critical';
      case 'WARNING': return 'severity-warning';
      default: return 'severity-info';
    }
  }

  getStatusClass(status: string): string {
    switch (status) {
      case 'OUT_OF_STOCK': return 'status-danger';
      case 'LOW_STOCK': return 'status-warning';
      case 'REORDER': return 'status-info';
      default: return 'status-ok';
    }
  }
}
