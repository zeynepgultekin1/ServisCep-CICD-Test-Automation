import type {
  ApiError,
  AssignmentResponse,
  AuthResponse,
  Device,
  DeviceType,
  Role,
  ServiceRequest,
  ServiceStatus,
} from "./types";

const TOKEN_KEY = "serviscep.access-token";

export interface Session {
  token: string;
  userId: number;
  email: string;
  role: Role;
}

export function currentSession(): Session | null {
  const token = localStorage.getItem(TOKEN_KEY);
  if (!token) return null;
  try {
    const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/"))) as {
      userId?: number;
      sub?: string;
      role?: Role;
      exp?: number;
    };
    if (!payload.userId || !payload.sub || !payload.role || !payload.exp || payload.exp * 1000 <= Date.now()) {
      localStorage.removeItem(TOKEN_KEY);
      return null;
    }
    return { token, userId: payload.userId, email: payload.sub, role: payload.role };
  } catch {
    localStorage.removeItem(TOKEN_KEY);
    return null;
  }
}

export function saveSession(response: AuthResponse): Session {
  localStorage.setItem(TOKEN_KEY, response.accessToken);
  return {
    token: response.accessToken,
    userId: response.kullaniciId,
    email: response.email,
    role: response.rol,
  };
}

export function clearSession(): void {
  localStorage.removeItem(TOKEN_KEY);
}

async function request<T>(path: string, method = "GET", body?: unknown, token?: string): Promise<T> {
  const headers = new Headers({ Accept: "application/json" });
  if (body !== undefined) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", `Bearer ${token}`);

  const response = await fetch(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  const result = text ? (JSON.parse(text) as unknown) : undefined;
  if (!response.ok) {
    const error = result as ApiError | undefined;
    const details = error?.fieldErrors
      ? Object.values(error.fieldErrors).join(" ")
      : undefined;
    throw new Error(details || error?.message || error?.error || `İstek başarısız oldu (${response.status}).`);
  }
  return result as T;
}

export const api = {
  register: (form: { ad: string; soyad: string; email: string; sifre: string; telefon?: string }) =>
    request<AuthResponse>("/api/auth/register", "POST", form),
  login: (form: { email: string; sifre: string }) =>
    request<AuthResponse>("/api/auth/login", "POST", form),
  devices: (token: string) => request<Device[]>("/api/cihazlar", "GET", undefined, token),
  createDevice: (
    token: string,
    form: {
      cihazTuru: DeviceType;
      marka: string;
      model: string;
      seriNumarasi?: string;
      aciklama?: string;
    },
  ) => request<Device>("/api/cihazlar", "POST", form, token),
  requests: (token: string) => request<ServiceRequest[]>("/api/servis-talepleri", "GET", undefined, token),
  createRequest: (token: string, form: { cihazId: number; arizaAciklamasi: string }) =>
    request<ServiceRequest>("/api/servis-talepleri", "POST", form, token),
  managerRequests: (token: string) =>
    request<ServiceRequest[]>("/api/yonetici/servis-talepleri", "GET", undefined, token),
  assign: (token: string, requestId: number, technicianId: number) =>
    request<AssignmentResponse>(
      `/api/yonetici/servis-talepleri/${requestId}/atama`,
      "POST",
      { teknikPersonelId: technicianId },
      token,
    ),
  technicianRequests: (token: string) =>
    request<ServiceRequest[]>("/api/teknik-personel/servis-talepleri", "GET", undefined, token),
  createRepair: (
    token: string,
    requestId: number,
    form: { arizaTespit: string; yapilanIslem: string; maliyet: number },
  ) =>
    request<unknown>(
      `/api/teknik-personel/servis-talepleri/${requestId}/onarim-islemleri`,
      "POST",
      form,
      token,
    ),
  updateStatus: (token: string, requestId: number, yeniDurum: ServiceStatus, aciklama: string) =>
    request<ServiceRequest>(
      `/api/teknik-personel/servis-talepleri/${requestId}/durum`,
      "PATCH",
      { yeniDurum, aciklama },
      token,
    ),
};
