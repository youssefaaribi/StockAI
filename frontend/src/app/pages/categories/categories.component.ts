import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../components/navbar/navbar.component';
import { CategoryService } from '../../services/category.service';
import { Category } from '../../models';

@Component({
  selector: 'app-categories',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  templateUrl: './categories.component.html',
  styleUrl: './categories.component.css'
})
export class CategoriesComponent implements OnInit {
  categories: Category[] = [];
  loading = true;
  error = '';
  showModal = false;
  editingCategory: Category | null = null;
  formData: Partial<Category> = { name: '', description: '', color: '#3498db' };
  formError = '';
  saving = false;

  constructor(private categoryService: CategoryService) {}

  ngOnInit(): void {
    this.loadCategories();
  }

  loadCategories(): void {
    this.loading = true;
    this.categoryService.getAll().subscribe({
      next: (data) => { this.categories = data; this.loading = false; },
      error: () => { this.error = 'Erreur lors du chargement'; this.loading = false; }
    });
  }

  openCreateModal(): void {
    this.editingCategory = null;
    this.formData = { name: '', description: '', color: '#3498db' };
    this.formError = '';
    this.showModal = true;
  }

  openEditModal(cat: Category): void {
    this.editingCategory = cat;
    this.formData = { name: cat.name, description: cat.description, color: cat.color || '#3498db' };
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
    const request = this.editingCategory
      ? this.categoryService.update(this.editingCategory.id, this.formData)
      : this.categoryService.create(this.formData);

    request.subscribe({
      next: () => { this.closeModal(); this.loadCategories(); this.saving = false; },
      error: (err) => { this.formError = err.error?.message || 'Erreur'; this.saving = false; }
    });
  }

  delete(cat: Category): void {
    if (confirm(`Supprimer "${cat.name}" ?`)) {
      this.categoryService.delete(cat.id).subscribe({
        next: () => this.loadCategories(),
        error: () => alert('Erreur lors de la suppression')
      });
    }
  }
}
