export interface User {
  id: string;
  email: string;
  fullName: string;
  status: 'PENDING' | 'ACTIVE' | 'SUSPENDED';
  roles: string[];
}

export interface AuthResponse {
  accessToken: string;
  user: User;
}

export interface Category {
  id: string;
  name: string;
  slug: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Product {
  id: string;
  shopId: string;
  shopName: string;
  sellerId: string;
  categoryId: string | null;
  categoryName: string | null;
  categorySlug: string | null;
  title: string;
  description: string | null;
  priceCents: number;
  stock: number;
  imageUrl: string | null;
  createdAt: string;
}

export interface Shop {
  id: string;
  ownerId: string;
  name: string;
  description: string | null;
  status: string;
}

export interface RentalItem {
  id: string;
  ownerId: string;
  categoryId: string | null;
  categoryName: string | null;
  title: string;
  description: string | null;
  dailyPriceCents: number;
  depositCents: number;
  status: string;
  imageUrl: string | null;
  createdAt: string;
}

export interface DateRange {
  startDate: string;
  endDate: string;
  status: string;
}

export interface CartLine {
  id: string;
  productId: string;
  shopId: string;
  sellerId: string;
  title: string;
  unitPriceCents: number;
  quantity: number;
  lineTotalCents: number;
  availableStock: number;
  imageUrl: string | null;
}

export interface CartView {
  items: CartLine[];
  totalCents: number;
}

export interface OrderLine {
  id: string;
  productId: string;
  shopId: string;
  sellerId: string;
  title: string;
  unitPriceCents: number;
  quantity: number;
  lineTotalCents: number;
  commissionCents: number;
}

export interface OrderView {
  id: string;
  buyerId: string;
  status: string;
  totalCents: number;
  commissionCents: number;
  termsAcceptedAt: string;
  createdAt: string;
  lines: OrderLine[];
}

export interface CreateOrderResult {
  orderId: string;
  status: string;
  totalCents: number;
  commissionCents: number;
  checkoutUrl: string;
}

export interface RentalView {
  id: string;
  itemId: string;
  itemTitle: string;
  renterId: string;
  lenderId: string;
  status: string;
  startDate: string;
  endDate: string;
  rentCents: number;
  depositCents: number;
  platformFeeCents: number;
  commissionCents: number;
  depositStatus: string;
  contractId: string | null;
  rentPaymentId: string | null;
  depositPaymentId: string | null;
  createdAt: string;
}

export interface CreateRentalResult {
  rentalId: string;
  status: string;
  rentCents: number;
  platformFeeCents: number;
  commissionCents: number;
  depositCents: number;
  rentCheckoutUrl: string;
  depositCheckoutUrl: string | null;
}

export interface ContractInfo {
  id: string;
  rentalId: string;
  contractNumber: string;
  renterId: string;
  lenderId: string;
  sha256Hex: string;
  certFingerprint: string;
  signedAt: string;
  tsaTime: string;
  pdfAvailable: boolean;
  acceptances: { userId: string; acceptedAt: string; ipAddress: string | null }[];
}

export interface VerificationResult {
  valid: boolean;
  checks: { name: string; valid: boolean; detail: string }[];
}

export interface ReviewView {
  id: string;
  authorId: string;
  targetUserId: string;
  orderId: string | null;
  rentalId: string | null;
  productId: string | null;
  rentalItemId: string | null;
  rating: number;
  comment: string | null;
  createdAt: string;
}

export interface ReviewSummary {
  reviews: ReviewView[];
  count: number;
  average: number;
  bayesianAverage: number;
}

export interface TermsInfo {
  id: string;
  kind: string;
  version: string;
  content: string;
  publishedAt: string;
}

export interface DisputeInfo {
  id: string;
  rentalId: string;
  openedBy: string;
  reason: string | null;
  status: string;
  resolution: string | null;
  captureCents: number | null;
  resolvedBy: string | null;
  resolvedAt: string | null;
  createdAt: string;
}

