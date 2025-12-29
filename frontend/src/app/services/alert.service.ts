import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { Alert } from '../models';

@Injectable({
  providedIn: 'root'
})
export class AlertService {
  private readonly API_URL = 'http://localhost:8080/api/alerts';

  constructor(private http: HttpClient) {}

  getAll(): Observable<Alert[]> {
    return this.http.get<Alert[]>(this.API_URL);
  }

  getById(id: number): Observable<Alert> {
    return this.http.get<Alert>(`${this.API_URL}/${id}`);
  }

  getUnread(): Observable<Alert[]> {
    return this.http.get<Alert[]>(`${this.API_URL}/unread`);
  }

  getUnresolved(): Observable<Alert[]> {
    return this.http.get<Alert[]>(`${this.API_URL}/unresolved`);
  }

  getByPriority(): Observable<Alert[]> {
    return this.http.get<Alert[]>(`${this.API_URL}/priority`);
  }

  getUnreadCount(): Observable<number> {
    return this.http.get<{ unread: number; unresolved: number }>(`${this.API_URL}/count`).pipe(
      map(result => result.unread)
    );
  }

  markAsRead(id: number): Observable<void> {
    return this.http.patch<void>(`${this.API_URL}/${id}/read`, {});
  }

  markAllAsRead(): Observable<void> {
    return this.http.patch<void>(`${this.API_URL}/read-all`, {});
  }

  resolve(id: number): Observable<void> {
    return this.http.patch<void>(`${this.API_URL}/${id}/resolve`, {});
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.API_URL}/${id}`);
  }
}
