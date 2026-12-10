export interface CreateWishRequest {
  name: string;
  description: string | null;
}

export interface WishResponse {
  id: string;
  name: string;
  description: string | null;
  hasImage: boolean;
  createdAt: string;
  updatedAt: string;
}

export type WishMode = 'host' | 'guest';

export type ImageAction = 'KEEP' | 'REPLACE' | 'REMOVE';
