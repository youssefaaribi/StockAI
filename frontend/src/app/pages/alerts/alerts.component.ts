import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../components/navbar/navbar.component';
import { AlertService } from '../../services/alert.service';
import { Alert } from '../../models';

@Component({
  selector: 'app-alerts',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  templateUrl: './alerts.component.html',
  styleUrl: './alerts.component.css'
})
export class AlertsComponent implements OnInit {
  alerts: Alert[] = [];
  loading = true;
  error = '';
  filterSeverity = '';
  filterRead = '';

  constructor(private alertService: AlertService) {}

  ngOnInit(): void {
    this.loadAlerts();
  }

  loadAlerts(): void {
    this.loading = true;
    this.alertService.getAll().subscribe({
      next: (data) => { this.alerts = data; this.loading = false; },
      error: () => { this.error = 'Erreur lors du chargement des alertes'; this.loading = false; }
    });
  }

  get filteredAlerts(): Alert[] {
    return this.alerts.filter(a => {
      const matchesSeverity = !this.filterSeverity || a.severity === this.filterSeverity;
      const matchesRead = this.filterRead === '' || (this.filterRead === 'unread' ? !a.read : a.read);
      return matchesSeverity && matchesRead;
    });
  }

  markAsRead(alert: Alert): void {
    this.alertService.markAsRead(alert.id).subscribe(() => {
      alert.read = true;
    });
  }

  markAllAsRead(): void {
    this.alertService.markAllAsRead().subscribe(() => {
      this.alerts.forEach(a => a.read = true);
    });
  }

  resolve(alert: Alert): void {
    this.alertService.resolve(alert.id).subscribe(() => {
      alert.resolved = true;
    });
  }

  deleteAlert(alert: Alert): void {
    if (confirm('Supprimer cette alerte ?')) {
      this.alertService.delete(alert.id).subscribe(() => {
        this.alerts = this.alerts.filter(a => a.id !== alert.id);
      });
    }
  }

  getSeverityClass(severity: string): string {
    switch (severity) {
      case 'CRITICAL': return 'severity-critical';
      case 'WARNING': return 'severity-warning';
      default: return 'severity-info';
    }
  }

  getSeverityIcon(severity: string): string {
    switch (severity) {
      case 'CRITICAL': return '🔴';
      case 'WARNING': return '🟠';
      default: return '🔵';
    }
  }

  formatDate(date: string): string {
    return new Date(date).toLocaleString('fr-FR');
  }
}
