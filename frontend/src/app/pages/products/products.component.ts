import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../components/navbar/navbar.component';
import { ProductService } from '../../services/product.service';
import { CategoryService } from '../../services/category.service';
import { SupplierService } from '../../services/supplier.service';
import { AuthService } from '../../services/auth.service';
import { Product, ProductDTO, Category, Supplier } from '../../models';

@Component({
  selector: 'app-products',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  templateUrl: './products.component.html',
  styleUrl: './products.component.css'
})
export class ProductsComponent implements OnInit {
  products: Product[] = [];
  filteredProducts: Product[] = [];
  categories: Category[] = [];
  suppliers: Supplier[] = [];
  loading = true;
  error = '';

  searchQuery = '';
  filterCategory = '';
  filterStatus = '';

  showModal = false;
  editingProduct: Product | null = null;
  formData: ProductDTO = this.getEmptyForm();
  formError = '';
  saving = false;

  constructor(
    private productService: ProductService,
    private categoryService: CategoryService,
    private supplierService: SupplierService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.loading = true;
    this.productService.getAll().subscribe({
      next: (products) => {
        this.products = products;
        this.applyFilters();
        this.loading = false;
      },
      error: () => {
        this.error = 'Erreur lors du chargement des produits';
        this.loading = false;
      }
    });

    this.categoryService.getAll().subscribe({
      next: (categories) => this.categories = categories
    });

    this.supplierService.getAll().subscribe({
      next: (suppliers) => this.suppliers = suppliers
    });
  }

  applyFilters(): void {
    this.filteredProducts = this.products.filter(product => {
      const matchesSearch = !this.searchQuery ||
        product.name.toLowerCase().includes(this.searchQuery.toLowerCase()) ||
        product.sku.toLowerCase().includes(this.searchQuery.toLowerCase());

      const matchesCategory = !this.filterCategory ||
        product.category?.id?.toString() === this.filterCategory;

      const matchesStatus = !this.filterStatus ||
        this.getStockStatus(product) === this.filterStatus;

      return matchesSearch && matchesCategory && matchesStatus;
    });
  }

  getStockStatus(product: Product): string {
    if (product.currentStock <= 0) return 'OUT_OF_STOCK';
    if (product.minStock && product.currentStock <= product.minStock) return 'LOW_STOCK';
    if (product.reorderPoint && product.currentStock <= product.reorderPoint) return 'REORDER';
    return 'IN_STOCK';
  }

  getStatusClass(product: Product): string {
    const status = this.getStockStatus(product);
    switch (status) {
      case 'OUT_OF_STOCK': return 'status-danger';
      case 'LOW_STOCK': return 'status-warning';
      case 'REORDER': return 'status-info';
      default: return 'status-ok';
    }
  }

  formatCurrency(value: number): string {
    return new Intl.NumberFormat('fr-FR', {
      style: 'currency',
      currency: 'EUR'
    }).format(value);
  }

  openCreateModal(): void {
    this.editingProduct = null;
    this.formData = this.getEmptyForm();
    this.formError = '';
    this.showModal = true;
  }

  openEditModal(product: Product): void {
    this.editingProduct = product;
    this.formData = {
      sku: product.sku,
      name: product.name,
      description: product.description,
      unitPrice: product.unitPrice,
      costPrice: product.costPrice,
      currentStock: product.currentStock,
      minStock: product.minStock,
      maxStock: product.maxStock,
      reorderPoint: product.reorderPoint,
      reorderQuantity: product.reorderQuantity,
      unit: product.unit,
      imageUrl: product.imageUrl,
      barcode: product.barcode,
      categoryId: product.category?.id,
      supplierId: product.supplier?.id,
      active: product.active
    };
    this.formError = '';
    this.showModal = true;
  }

  closeModal(): void {
    this.showModal = false;
    this.editingProduct = null;
    this.formError = '';
  }

  saveProduct(): void {
    if (!this.formData.sku || !this.formData.name || !this.formData.unitPrice) {
      this.formError = 'Veuillez remplir les champs obligatoires';
      return;
    }

    this.saving = true;
    this.formError = '';

    const request = this.editingProduct
      ? this.productService.update(this.editingProduct.id, this.formData)
      : this.productService.create(this.formData);

    request.subscribe({
      next: () => {
        this.closeModal();
        this.loadData();
        this.saving = false;
      },
      error: (err) => {
        this.formError = err.error?.message || 'Erreur lors de la sauvegarde';
        this.saving = false;
      }
    });
  }

  deleteProduct(product: Product): void {
    if (confirm(`Voulez-vous vraiment supprimer "${product.name}" ?`)) {
      this.productService.delete(product.id).subscribe({
        next: () => this.loadData(),
        error: () => alert('Erreur lors de la suppression')
      });
    }
  }

  toggleActive(product: Product): void {
    this.productService.toggleActive(product.id).subscribe({
      next: () => this.loadData(),
      error: () => alert('Erreur lors de la modification')
    });
  }

  get isManager(): boolean {
    return this.authService.isManager();
  }

  private getEmptyForm(): ProductDTO {
    return {
      sku: '',
      name: '',
      description: '',
      unitPrice: 0,
      costPrice: 0,
      currentStock: 0,
      minStock: 10,
      maxStock: 100,
      reorderPoint: 15,
      reorderQuantity: 50,
      unit: 'piece',
      imageUrl: '',
      barcode: '',
      categoryId: undefined,
      supplierId: undefined,
      active: true
    };
  }
}
