// User and Authentication
export interface User {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  role: 'USER' | 'MANAGER' | 'ADMIN';
  active: boolean;
  createdAt?: string;
  lastLogin?: string;
}

export interface AuthRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
}

export interface AuthResponse {
  token: string;
  type: string;
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  role: 'USER' | 'MANAGER' | 'ADMIN';
}

// Category
export interface Category {
  id: number;
  name: string;
  description?: string;
  color?: string;
}

// Supplier
export interface Supplier {
  id: number;
  name: string;
  contactName?: string;
  email?: string;
  phone?: string;
  address?: string;
  city?: string;
  country?: string;
  deliveryDays?: number;
  rating?: number;
  active: boolean;
}

// Product
export interface Product {
  id: number;
  sku: string;
  name: string;
  description?: string;
  unitPrice: number;
  costPrice?: number;
  currentStock: number;
  minStock?: number;
  maxStock?: number;
  reorderPoint?: number;
  reorderQuantity?: number;
  unit?: string;
  imageUrl?: string;
  barcode?: string;
  active: boolean;
  category?: Category;
  supplier?: Supplier;
  createdAt?: string;
  updatedAt?: string;
  stockStatus?: 'IN_STOCK' | 'LOW_STOCK' | 'REORDER' | 'OUT_OF_STOCK';
  stockValue?: number;
}

export interface ProductDTO {
  id?: number;
  sku: string;
  name: string;
  description?: string;
  unitPrice: number;
  costPrice?: number;
  currentStock: number;
  minStock?: number;
  maxStock?: number;
  reorderPoint?: number;
  reorderQuantity?: number;
  unit?: string;
  imageUrl?: string;
  barcode?: string;
  categoryId?: number;
  supplierId?: number;
  active: boolean;
}

// Stock Movement
export type MovementType = 'IN' | 'OUT' | 'ADJUSTMENT' | 'TRANSFER' | 'RETURN' | 'DAMAGE' | 'EXPIRED';

export interface StockMovement {
  id: number;
  product: Product;
  type: MovementType;
  quantity: number;
  previousStock?: number;
  newStock?: number;
  reference?: string;
  notes?: string;
  createdBy?: User;
  createdAt: string;
}

export interface StockMovementDTO {
  productId: number;
  type: MovementType;
  quantity: number;
  reference?: string;
  notes?: string;
}

// Alert
export type AlertType = 'LOW_STOCK' | 'OUT_OF_STOCK' | 'OVERSTOCK' | 'EXPIRING_SOON' |
  'PRICE_CHANGE' | 'DEMAND_SPIKE' | 'DEMAND_DROP' | 'REORDER_SUGGESTION' | 'ANOMALY_DETECTED';

export type AlertSeverity = 'INFO' | 'WARNING' | 'CRITICAL';

export interface Alert {
  id: number;
  type: AlertType;
  severity: AlertSeverity;
  title: string;
  message?: string;
  product?: Product;
  read: boolean;
  resolved: boolean;
  resolvedAt?: string;
  resolvedBy?: User;
  createdAt: string;
}

// Dashboard
export interface ProductStockInfo {
  id: number;
  sku: string;
  name: string;
  currentStock: number;
  minStock: number;
  status: string;
}

export interface AlertInfo {
  id: number;
  type: string;
  severity: string;
  title: string;
  productName?: string;
  createdAt: string;
}

export interface DashboardStats {
  totalProducts: number;
  totalCategories: number;
  totalSuppliers: number;
  totalStockValue: number;
  lowStockCount: number;
  outOfStockCount: number;
  unreadAlerts: number;
  movementsToday: number;
  productsByCategory: { [key: string]: number };
  movementsByType: { [key: string]: number };
  criticalProducts: ProductStockInfo[];
  recentAlerts: AlertInfo[];
}

// AI Predictions
export interface DailyPrediction {
  date: string;
  predictedDemand: number;
  predictedStock: number;
  confidenceLow: number;
  confidenceHigh: number;
}

export interface PredictionResult {
  productId: number;
  productName: string;
  sku: string;
  currentStock: number;
  predictions: DailyPrediction[];
  daysUntilStockout: number;
  stockoutDate?: string;
  recommendedReorderQuantity: number;
  suggestedReorderDate?: string;
  averageDailyDemand: number;
  confidence: number;
  riskLevel: string;
  recommendations: string[];
}

export interface AnomalyResult {
  movementId: number;
  productId: number;
  productName: string;
  movementType: string;
  quantity: number;
  expectedRange: string;
  zScore: number;
  severity: string;
  detectedAt: string;
  description: string;
}

export interface OptimizationResult {
  productId: number;
  productName: string;
  sku: string;
  currentStock: number;
  currentMinStock?: number;
  currentMaxStock?: number;
  currentReorderPoint?: number;
  optimalSafetyStock: number;
  optimalReorderPoint: number;
  optimalOrderQuantity: number;
  optimalMaxStock: number;
  averageDailyDemand: number;
  currentHoldingCost: number;
  optimizedHoldingCost: number;
  potentialSavings: number;
  suggestions: string[];
}

export interface ProductOrder {
  productId: number;
  productName: string;
  sku: string;
  currentStock: number;
  suggestedQuantity: number;
  unitCost?: number;
  lineCost?: number;
  urgency: string;
}

export interface ReorderSuggestion {
  supplierId: number;
  supplierName: string;
  supplierEmail?: string;
  deliveryDays?: number;
  products: ProductOrder[];
  totalProducts: number;
  totalCost: number;
}
