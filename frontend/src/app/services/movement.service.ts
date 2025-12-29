import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { StockMovement, StockMovementDTO } from '../models';

@Injectable({
  providedIn: 'root'
})
export class MovementService {
  private readonly API_URL = 'http://localhost:8080/api/movements';

  constructor(private http: HttpClient) {}

  getAll(): Observable<StockMovement[]> {
    return this.http.get<StockMovement[]>(this.API_URL);
  }

  getByProduct(productId: number): Observable<StockMovement[]> {
    return this.http.get<StockMovement[]>(`${this.API_URL}/product/${productId}`);
  }

  stockIn(dto: StockMovementDTO): Observable<StockMovement> {
    return this.http.post<StockMovement>(`${this.API_URL}/in`, dto);
  }

  stockOut(dto: StockMovementDTO): Observable<StockMovement> {
    return this.http.post<StockMovement>(`${this.API_URL}/out`, dto);
  }

  adjust(dto: StockMovementDTO): Observable<StockMovement> {
    return this.http.post<StockMovement>(`${this.API_URL}/adjust`, dto);
  }
}
