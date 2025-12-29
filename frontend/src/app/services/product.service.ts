import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Product, ProductDTO } from '../models';

@Injectable({
  providedIn: 'root'
})
export class ProductService {
  private readonly API_URL = 'http://localhost:8080/api/products';

  constructor(private http: HttpClient) {}

  getAll(): Observable<Product[]> {
    return this.http.get<Product[]>(this.API_URL);
  }

  getById(id: number): Observable<Product> {
    return this.http.get<Product>(`${this.API_URL}/${id}`);
  }

  getBySku(sku: string): Observable<Product> {
    return this.http.get<Product>(`${this.API_URL}/sku/${sku}`);
  }

  getByCategory(categoryId: number): Observable<Product[]> {
    return this.http.get<Product[]>(`${this.API_URL}/category/${categoryId}`);
  }

  getBySupplier(supplierId: number): Observable<Product[]> {
    return this.http.get<Product[]>(`${this.API_URL}/supplier/${supplierId}`);
  }

  getLowStock(): Observable<Product[]> {
    return this.http.get<Product[]>(`${this.API_URL}/low-stock`);
  }

  getOutOfStock(): Observable<Product[]> {
    return this.http.get<Product[]>(`${this.API_URL}/out-of-stock`);
  }

  search(query: string): Observable<Product[]> {
    return this.http.get<Product[]>(`${this.API_URL}/search`, {
      params: new HttpParams().set('q', query)
    });
  }

  create(product: ProductDTO): Observable<Product> {
    return this.http.post<Product>(this.API_URL, product);
  }

  update(id: number, product: ProductDTO): Observable<Product> {
    return this.http.put<Product>(`${this.API_URL}/${id}`, product);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.API_URL}/${id}`);
  }

  toggleActive(id: number): Observable<void> {
    return this.http.patch<void>(`${this.API_URL}/${id}/toggle-active`, {});
  }
}
