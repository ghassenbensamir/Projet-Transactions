export function money(cents: number | null | undefined): string {
  if (cents == null) {
    return '-';
  }
  return (cents / 100).toFixed(2) + ' €';
}

export function centsFromEuros(value: number | string | null | undefined): number | null {
  if (value === null || value === undefined || value === '') {
    return null;
  }
  const number = typeof value === 'number' ? value : Number(String(value).replace(',', '.'));
  if (Number.isNaN(number)) {
    return null;
  }
  return Math.round(number * 100);
}

export function apiError(error: any, fallback = 'Une erreur est survenue'): string {
  const detail = error?.error?.detail;
  if (typeof detail === 'string' && detail.length > 0) {
    return detail;
  }
  if (typeof error?.error?.message === 'string') {
    return error.error.message;
  }
  return fallback;
}

export function statusClass(status: string): string {
  if (['PAID', 'COMPLETED', 'ACTIVE', 'AUTHORIZED', 'RELEASED', 'SUCCESS', 'CONFIRMED', 'DELIVERED'].includes(status)) {
    return 'ok';
  }
  if (['PENDING_PAYMENT', 'PENDING', 'SHIPPED', 'RETURNED', 'DISPUTED'].includes(status)) {
    return 'warn';
  }
  if (['CANCELLED', 'PAYMENT_FAILED', 'FAILED', 'SUSPENDED', 'REFUNDED', 'CAPTURED'].includes(status)) {
    return 'bad';
  }
  return 'info';
}

export function stars(rating: number): string {
  return '★'.repeat(rating) + '☆'.repeat(5 - rating);
}

