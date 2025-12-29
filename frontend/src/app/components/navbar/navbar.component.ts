import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { AlertService } from '../../services/alert.service';
import { User } from '../../models';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.css'
})
export class NavbarComponent implements OnInit {
  currentUser: User | null = null;
  unreadAlerts = 0;
  isMenuOpen = false;
  isLoggedIn = false;

  constructor(
    private authService: AuthService,
    private alertService: AlertService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.isLoggedIn = this.authService.isLoggedIn();

    this.authService.currentUser$.subscribe(user => {
      this.currentUser = user;
      this.isLoggedIn = this.authService.isLoggedIn();
      if (user) {
        this.loadUnreadAlerts();
      } else if (this.isLoggedIn) {
        this.authService.refreshUserInfo().subscribe({
          next: (u) => {
            this.currentUser = u;
            this.loadUnreadAlerts();
          },
          error: () => {
            this.authService.logout();
            this.isLoggedIn = false;
          }
        });
      }
    });
  }

  loadUnreadAlerts(): void {
    this.alertService.getUnreadCount().subscribe({
      next: (count) => this.unreadAlerts = count,
      error: () => this.unreadAlerts = 0
    });
  }

  toggleMenu(): void {
    this.isMenuOpen = !this.isMenuOpen;
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  get isManager(): boolean {
    return this.currentUser?.role === 'MANAGER' || this.currentUser?.role === 'ADMIN';
  }

  get isAdmin(): boolean {
    return this.currentUser?.role === 'ADMIN';
  }
}
