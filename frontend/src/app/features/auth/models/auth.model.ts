export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface RegisterResponse {
  id: string;
  name: string;
  email: string;
}

export interface ApiError {
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}