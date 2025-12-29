import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../components/navbar/navbar.component';
import { MovementService } from '../../services/movement.service';
import { ProductService } from '../../services/product.service';
import { StockMovement, StockMovementDTO, Product, MovementType } from '../../models';

@Component({
  selector: 'app-movements',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  templateUrl: './movements.component.html',
  styleUrl: './movements.component.css'
})
export class MovementsComponent implements OnInit {
  movements: StockMovement[] = [];
  products: Product[] = [];
  loading = true;
  error = '';

  showModal = false;
  formData: StockMovementDTO = { productId: 0, type: 'IN', quantity: 0 };
  formError = '';
  saving = false;

  filterType = '';
  searchQuery = '';

  constructor(
    private movementService: MovementService,
    private productService: ProductService
  ) {}

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.loading = true;
    this.movementService.getAll().subscribe({
      next: (movements) => {
        this.movements = movements;
        this.loading = false;
      },
      error: () => {
        this.error = 'Erreur lors du chargement des mouvements';
        this.loading = false;
      }
    });

    this.productService.getAll().subscribe({
      next: (products) => this.products = products
    });
  }

  get filteredMovements(): StockMovement[] {
    return this.movements.filter(m => {
      const matchesType = !this.filterType || m.type === this.filterType;
      const matchesSearch = !this.searchQuery ||
        m.product?.name?.toLowerCase().includes(this.searchQuery.toLowerCase()) ||
        m.product?.sku?.toLowerCase().includes(this.searchQuery.toLowerCase());
      return matchesType && matchesSearch;
    });
  }

  getTypeClass(type: string): string {
    switch (type) {
      case 'IN': return 'type-in';
      case 'OUT': return 'type-out';
      case 'ADJUSTMENT': return 'type-adjustment';
      default: return 'type-other';
    }
  }

  getTypeLabel(type: string): string {
    const labels: { [key: string]: string } = {
      'IN': 'Entree',
      'OUT': 'Sortie',
      'ADJUSTMENT': 'Ajustement',
      'TRANSFER': 'Transfert',
      'RETURN': 'Retour',
      'DAMAGE': 'Dommage',
      'EXPIRED': 'Expire'
    };
    return labels[type] || type;
  }

  openModal(type: MovementType): void {
    this.formData = { productId: 0, type, quantity: 0 };
    this.formError = '';
    this.showModal = true;
  }

  closeModal(): void {
    this.showModal = false;
    this.formError = '';
  }

  saveMovement(): void {
    if (!this.formData.productId || this.formData.quantity <= 0) {
      this.formError = 'Veuillez selectionner un produit et une quantite valide';
      return;
    }

    this.saving = true;
    this.formError = '';

    let request;
    switch (this.formData.type) {
      case 'IN':
        request = this.movementService.stockIn(this.formData);
        break;
      case 'OUT':
        request = this.movementService.stockOut(this.formData);
        break;
      default:
        request = this.movementService.adjust(this.formData);
    }

    request.subscribe({
      next: () => {
        this.closeModal();
        this.loadData();
        this.saving = false;
      },
      error: (err) => {
        this.formError = err.error?.message || 'Erreur lors de l\'enregistrement';
        this.saving = false;
      }
    });
  }

  formatDate(date: string): string {
    return new Date(date).toLocaleString('fr-FR');
  }
}
