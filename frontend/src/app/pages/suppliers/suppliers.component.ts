import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../components/navbar/navbar.component';
import { SupplierService } from '../../services/supplier.service';
import { Supplier } from '../../models';

@Component({
  selector: 'app-suppliers',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  templateUrl: './suppliers.component.html',
  styleUrl: './suppliers.component.css'
})
export class SuppliersComponent implements OnInit {
  suppliers: Supplier[] = [];
  loading = true;
  error = '';
  showModal = false;
  editingSupplier: Supplier | null = null;
  formData: Partial<Supplier> = this.getEmptyForm();
  formError = '';
  saving = false;

  constructor(private supplierService: SupplierService) {}

  ngOnInit(): void {
    this.loadSuppliers();
  }

  loadSuppliers(): void {
    this.loading = true;
    this.supplierService.getAll().subscribe({
      next: (data) => { this.suppliers = data; this.loading = false; },
      error: () => { this.error = 'Erreur lors du chargement'; this.loading = false; }
    });
  }

  openCreateModal(): void {
    this.editingSupplier = null;
    this.formData = this.getEmptyForm();
    this.formError = '';
    this.showModal = true;
  }

  openEditModal(sup: Supplier): void {
    this.editingSupplier = sup;
    this.formData = { ...sup };
    this.formError = '';
    this.showModal = true;
  }

  closeModal(): void {
    this.showModal = false;
    this.formError = '';
  }

  save(): void {
    if (!this.formData.name) {
      this.formError = 'Le nom est obligatoire';
      return;
    }
    this.saving = true;
    const request = this.editingSupplier
      ? this.supplierService.update(this.editingSupplier.id, this.formData)
      : this.supplierService.create(this.formData);

    request.subscribe({
      next: () => { this.closeModal(); this.loadSuppliers(); this.saving = false; },
      error: (err) => { this.formError = err.error?.message || 'Erreur'; this.saving = false; }
    });
  }

  delete(sup: Supplier): void {
    if (confirm(`Supprimer "${sup.name}" ?`)) {
      this.supplierService.delete(sup.id).subscribe({
        next: () => this.loadSuppliers(),
        error: () => alert('Erreur lors de la suppression')
      });
    }
  }

  toggleActive(sup: Supplier): void {
    this.supplierService.toggleActive(sup.id).subscribe(() => this.loadSuppliers());
  }

  private getEmptyForm(): Partial<Supplier> {
    return { name: '', contactName: '', email: '', phone: '', address: '', city: '', country: '', deliveryDays: 3, active: true };
  }
}
