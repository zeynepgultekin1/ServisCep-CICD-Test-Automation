export type Role = "MUSTERI" | "TEKNIK_PERSONEL" | "YONETICI";

export type DeviceType =
  | "BILGISAYAR"
  | "DIZUSTU_BILGISAYAR"
  | "TELEFON"
  | "TABLET"
  | "DIGER";

export type ServiceStatus =
  | "BEKLEMEDE"
  | "INCELEMEDE"
  | "ONARIMDA"
  | "TAMAMLANDI"
  | "IPTAL";

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  kullaniciId: number;
  email: string;
  rol: Role;
}

export interface Device {
  id: number;
  musteriId: number;
  cihazTuru: DeviceType;
  marka: string;
  model: string;
  seriNumarasi: string | null;
  aciklama: string | null;
  kayitTarihi: string;
}

export interface ServiceRequest {
  id: number;
  talepNo: string;
  musteriId: number;
  cihazId: number;
  arizaAciklamasi: string;
  durum: ServiceStatus;
  talepTarihi: string;
  sonGuncellemeTarihi: string;
}

export interface AssignmentResponse {
  id: number;
  servisTalebiId: number;
  teknikPersonelId: number;
  atayanYoneticiId: number;
  atamaTarihi: string;
  aktif: boolean;
}

export interface ApiError {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}
