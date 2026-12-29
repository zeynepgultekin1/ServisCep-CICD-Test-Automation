import { useCallback, useEffect, useMemo, useState, type FormEvent, type ReactNode } from "react";
import { api, clearSession, currentSession, saveSession, type Session } from "./api";
import type { Device, DeviceType, Role, ServiceRequest, ServiceStatus } from "./types";

type Screen = "dashboard" | "devices" | "requests" | "manager" | "technician";

const deviceTypes: { value: DeviceType; label: string }[] = [
  { value: "BILGISAYAR", label: "Bilgisayar" },
  { value: "DIZUSTU_BILGISAYAR", label: "Dizüstü bilgisayar" },
  { value: "TELEFON", label: "Telefon" },
  { value: "TABLET", label: "Tablet" },
  { value: "DIGER", label: "Diğer" },
];

const statuses: { value: ServiceStatus; label: string }[] = [
  { value: "BEKLEMEDE", label: "Beklemede" },
  { value: "INCELEMEDE", label: "İncelemede" },
  { value: "ONARIMDA", label: "Onarımda" },
  { value: "TAMAMLANDI", label: "Tamamlandı" },
  { value: "IPTAL", label: "İptal" },
];

const statusNames = Object.fromEntries(statuses.map((status) => [status.value, status.label]));

function formatDate(value: string): string {
  return new Intl.DateTimeFormat("tr-TR", { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

function App() {
  const [session, setSession] = useState<Session | null>(() => currentSession());
  const [authMode, setAuthMode] = useState<"login" | "register">("login");
  const [screen, setScreen] = useState<Screen>("dashboard");
  const [notice, setNotice] = useState<{ kind: "success" | "error"; text: string } | null>(null);

  const notify = useCallback((kind: "success" | "error", text: string) => {
    setNotice({ kind, text });
  }, []);

  const signIn = useCallback((next: Session) => {
    setSession(next);
    setScreen("dashboard");
    setNotice(null);
  }, []);

  const signOut = useCallback(() => {
    clearSession();
    setSession(null);
    setScreen("dashboard");
    setNotice({ kind: "success", text: "Oturum kapatıldı." });
  }, []);

  if (!session) {
    return (
      <AuthPage
        mode={authMode}
        onModeChange={setAuthMode}
        onAuthenticated={signIn}
        notice={notice}
        notify={notify}
      />
    );
  }

  const roleTitle: Record<Role, string> = {
    MUSTERI: "Müşteri",
    YONETICI: "Yönetici",
    TEKNIK_PERSONEL: "Teknik personel",
  };
  const navItems = navigationFor(session.role);
  const activeScreen = navItems.some((item) => item.key === screen) ? screen : navItems[0].key;

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <a className="brand" href="#" onClick={(event) => { event.preventDefault(); setScreen("dashboard"); }}>
          <span className="brand-mark">S</span>
          <span>Servis<span className="brand-light">Cep</span></span>
        </a>
        <div className="sidebar-label">MENÜ</div>
        <nav className="main-nav" aria-label="Ana menü">
          {navItems.map((item) => (
            <button
              className={`nav-item ${activeScreen === item.key ? "active" : ""}`}
              key={item.key}
              onClick={() => { setScreen(item.key); setNotice(null); }}
            >
              <span className="nav-icon">{item.icon}</span>{item.label}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="profile-chip">
            <span className="avatar">{session.email.slice(0, 1).toUpperCase()}</span>
            <span className="profile-copy"><strong>{roleTitle[session.role]}</strong><small>{session.email}</small></span>
          </div>
          <button className="logout-button" onClick={signOut}>Oturumu kapat <span>↗</span></button>
        </div>
      </aside>
      <main className="main-area">
        <header className="topbar">
          <div className="breadcrumb">ServisCep <span>/</span> {navItems.find((item) => item.key === activeScreen)?.label}</div>
          <div className="topbar-tag"><span className="online-dot" /> Güvenli oturum</div>
        </header>
        <section className="content">
          {notice && <Notice kind={notice.kind} text={notice.text} onClose={() => setNotice(null)} />}
          {activeScreen === "dashboard" && (
            <Dashboard session={session} onNavigate={setScreen} />
          )}
          {activeScreen === "devices" && <DevicesPage session={session} notify={notify} />}
          {activeScreen === "requests" && <CustomerRequestsPage session={session} notify={notify} />}
          {activeScreen === "manager" && <ManagerPage session={session} notify={notify} />}
          {activeScreen === "technician" && <TechnicianPage session={session} notify={notify} />}
        </section>
      </main>
    </div>
  );
}

function navigationFor(role: Role): { key: Screen; label: string; icon: string }[] {
  if (role === "YONETICI") return [
    { key: "dashboard", label: "Genel Bakış", icon: "⌂" },
    { key: "manager", label: "Servis talepleri", icon: "▤" },
  ];
  if (role === "TEKNIK_PERSONEL") return [
    { key: "dashboard", label: "Genel Bakış", icon: "⌂" },
    { key: "technician", label: "Atanan işler", icon: "◷" },
  ];
  return [
    { key: "dashboard", label: "Genel Bakış", icon: "⌂" },
    { key: "devices", label: "Cihazlarım", icon: "▣" },
    { key: "requests", label: "Servis taleplerim", icon: "▤" },
  ];
}

function AuthPage(props: {
  mode: "login" | "register";
  onModeChange: (mode: "login" | "register") => void;
  onAuthenticated: (session: Session) => void;
  notice: { kind: "success" | "error"; text: string } | null;
  notify: (kind: "success" | "error", text: string) => void;
}) {
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    const data = new FormData(event.currentTarget);
    try {
      const response = props.mode === "login"
        ? await api.login({ email: String(data.get("email")), sifre: String(data.get("sifre")) })
        : await api.register({
            ad: String(data.get("ad")),
            soyad: String(data.get("soyad")),
            email: String(data.get("email")),
            sifre: String(data.get("sifre")),
            telefon: String(data.get("telefon")) || undefined,
          });
      props.onAuthenticated(saveSession(response));
    } catch (error) {
      props.notify("error", messageOf(error));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-layout">
      <div className="auth-story">
        <a className="brand brand-on-dark" href="#"><span className="brand-mark">S</span><span>Servis<span className="brand-light">Cep</span></span></a>
        <div className="story-content">
          <span className="eyebrow eyebrow-light">TEKNİK SERVİS, KOLAY TAKİP</span>
          <h1>Cihazınızın servis süreci<br /><span>kontrolünüzde.</span></h1>
          <p>Servis talebinizi oluşturun, her adımı tek bir yerden takip edin.</p>
        </div>
        <div className="story-footer">Servis süreçlerinizi sadeleştirin <span>✳</span></div>
      </div>
      <div className="auth-main">
        <div className="auth-card">
          <span className="eyebrow">SERVİSCEP’E HOŞ GELDİNİZ</span>
          <h2>{props.mode === "login" ? "Hesabınıza giriş yapın" : "Yeni hesap oluşturun"}</h2>
          <p className="muted">{props.mode === "login" ? "Devam etmek için bilgilerinizi girin." : "Kayıt sonrası müşteri hesabınız oluşturulur."}</p>
          {props.notice && <Notice kind={props.notice.kind} text={props.notice.text} />}
          <form onSubmit={submit} className="form-stack">
            {props.mode === "register" && (
              <div className="field-row">
                <Field label="Ad" name="ad" placeholder="Adınız" required autoComplete="given-name" />
                <Field label="Soyad" name="soyad" placeholder="Soyadınız" required autoComplete="family-name" />
              </div>
            )}
            <Field label="E-posta adresi" name="email" type="email" placeholder="ornek@eposta.com" required autoComplete="email" />
            <Field label="Şifre" name="sifre" type="password" placeholder="En az 8 karakter" required minLength={props.mode === "register" ? 8 : undefined} autoComplete={props.mode === "login" ? "current-password" : "new-password"} />
            {props.mode === "register" && <Field label="Telefon (isteğe bağlı)" name="telefon" type="tel" placeholder="05xx xxx xx xx" autoComplete="tel" />}
            <button className="button button-primary button-wide" disabled={busy}>
              {busy ? "İşleniyor..." : props.mode === "login" ? "Giriş yap" : "Hesap oluştur"} <span>→</span>
            </button>
          </form>
          <div className="auth-switch">
            {props.mode === "login" ? "Henüz hesabınız yok mu?" : "Zaten hesabınız var mı?"}
            <button onClick={() => props.onModeChange(props.mode === "login" ? "register" : "login")}>
              {props.mode === "login" ? "Kayıt olun" : "Giriş yapın"}
            </button>
          </div>
        </div>
        <div className="auth-legal">Güvenli ve kolay servis takibi.</div>
      </div>
    </div>
  );
}

function Dashboard({ session, onNavigate }: { session: Session; onNavigate: (screen: Screen) => void }) {
  const greeting = useMemo(() => session.email.split("@")[0], [session.email]);
  const roleCopy: Record<Role, { title: string; subtitle: string; actions: { label: string; detail: string; screen: Screen; icon: string }[] }> = {
    MUSTERI: {
      title: "Servis süreçleriniz tek yerde.",
      subtitle: "Cihazlarınızı yönetin, yeni servis talebi oluşturun ve durumlarını takip edin.",
      actions: [
        { label: "Cihazlarım", detail: "Cihaz ekleyin ve kayıtlı cihazlarınızı görüntüleyin.", screen: "devices", icon: "▣" },
        { label: "Servis taleplerim", detail: "Yeni talep oluşturun veya mevcut servisleri izleyin.", screen: "requests", icon: "▤" },
      ],
    },
    YONETICI: {
      title: "Servis operasyonlarına genel bakış.",
      subtitle: "Talepleri inceleyin ve teknik personel atamalarını yönetin.",
      actions: [{ label: "Servis talepleri", detail: "Tüm talepleri görüntüleyin ve personele atayın.", screen: "manager", icon: "▤" }],
    },
    TEKNIK_PERSONEL: {
      title: "Atanan servis işlerinizi yönetin.",
      subtitle: "Servis taleplerinizi inceleyin, onarım bilgilerini kaydedin ve durumu güncelleyin.",
      actions: [{ label: "Atanan işler", detail: "İş listenizi ve servis detaylarını görüntüleyin.", screen: "technician", icon: "◷" }],
    },
  };
  const content = roleCopy[session.role];
  return (
    <>
      <div className="welcome-row">
        <div><span className="eyebrow">GENEL BAKIŞ</span><h1>Merhaba, {greeting}</h1><p className="muted">ServisCep çalışma alanınıza hoş geldiniz.</p></div>
        <span className="date-chip">{new Intl.DateTimeFormat("tr-TR", { dateStyle: "long" }).format(new Date())}</span>
      </div>
      <div className="hero-panel">
        <div className="hero-shape shape-one" /><div className="hero-shape shape-two" />
        <span className="hero-kicker">SERVİSCEP • {roleLabel(session.role).toLocaleUpperCase("tr-TR")}</span>
        <h2>{content.title}</h2><p>{content.subtitle}</p>
        {session.role === "MUSTERI" && <button className="button button-light" onClick={() => onNavigate("requests")}>Servis talebi oluştur <span>→</span></button>}
        <div className="hero-symbol">✳</div>
      </div>
      <div className="section-heading"><div><h2>Hızlı erişim</h2><p className="muted">Sık kullandığınız işlemlere buradan ulaşın.</p></div></div>
      <div className="action-grid">
        {content.actions.map((action) => (
          <button className="action-card" key={action.screen} onClick={() => onNavigate(action.screen)}>
            <span className="action-icon">{action.icon}</span><span className="action-title">{action.label}</span>
            <span className="action-detail">{action.detail}</span><span className="action-arrow">→</span>
          </button>
        ))}
      </div>
      <div className="info-strip"><span className="info-icon">i</span><span><strong>Bilginiz olsun</strong> İşlem yetkileri kullanıcı rolünüze göre belirlenir. Servis durumları backend kurallarına göre güncellenir.</span></div>
    </>
  );
}

function DevicesPage({ session, notify }: { session: Session; notify: (kind: "success" | "error", text: string) => void }) {
  const [devices, setDevices] = useState<Device[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try { setDevices(await api.devices(session.token)); }
    catch (error) { notify("error", messageOf(error)); }
    finally { setLoading(false); }
  }, [session.token, notify]);
  useEffect(() => { void load(); }, [load]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    setBusy(true);
    const data = new FormData(form);
    try {
      await api.createDevice(session.token, {
        cihazTuru: String(data.get("cihazTuru")) as DeviceType,
        marka: String(data.get("marka")),
        model: String(data.get("model")),
        seriNumarasi: String(data.get("seriNumarasi")) || undefined,
        aciklama: String(data.get("aciklama")) || undefined,
      });
      form.reset();
      notify("success", "Cihazınız kaydedildi.");
      await load();
    } catch (error) { notify("error", messageOf(error)); }
    finally { setBusy(false); }
  }

  return (
    <>
      <PageTitle eyebrow="CİHAZ YÖNETİMİ" title="Cihazlarım" subtitle="Servis talebi oluşturmak için önce cihazınızı kaydedin." />
      <div className="two-column">
        <Panel title="Yeni cihaz ekle" description="Cihaz bilgilerini girerek listenize ekleyin.">
          <form onSubmit={submit} className="form-stack">
            <label className="field"><span>Cihaz türü</span><select name="cihazTuru" required defaultValue=""><option value="" disabled>Tür seçin</option>{deviceTypes.map((type) => <option value={type.value} key={type.value}>{type.label}</option>)}</select></label>
            <div className="field-row"><Field label="Marka" name="marka" required placeholder="Örn. Samsung" /><Field label="Model" name="model" required placeholder="Örn. Galaxy S" /></div>
            <Field label="Seri numarası (isteğe bağlı)" name="seriNumarasi" placeholder="Seri numarası" />
            <label className="field"><span>Açıklama (isteğe bağlı)</span><textarea name="aciklama" rows={3} maxLength={1000} placeholder="Cihaz hakkında ek bilgi" /></label>
            <button className="button button-primary" disabled={busy}>{busy ? "Kaydediliyor..." : "Cihazı kaydet"} <span>→</span></button>
          </form>
        </Panel>
        <Panel title="Kayıtlı cihazlar" description={`${devices.length} cihaz listeleniyor.`}>
          {loading ? <Loading /> : devices.length === 0 ? <Empty title="Henüz cihaz eklemediniz" detail="İlk cihazınızı eklediğinizde burada görüntülenir." /> :
            <div className="device-list">{devices.map((device) => <div className="device-item" key={device.id}><span className="device-icon">▣</span><div className="device-copy"><strong>{device.marka} {device.model}</strong><span>{deviceTypes.find((type) => type.value === device.cihazTuru)?.label ?? device.cihazTuru}</span>{device.seriNumarasi && <small>Seri no: {device.seriNumarasi}</small>}</div><span className="tiny-status">Kayıtlı</span></div>)}</div>}
        </Panel>
      </div>
    </>
  );
}

function CustomerRequestsPage({ session, notify }: { session: Session; notify: (kind: "success" | "error", text: string) => void }) {
  const [devices, setDevices] = useState<Device[]>([]);
  const [requests, setRequests] = useState<ServiceRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [deviceList, requestList] = await Promise.all([api.devices(session.token), api.requests(session.token)]);
      setDevices(deviceList);
      setRequests(requestList);
    } catch (error) { notify("error", messageOf(error)); }
    finally { setLoading(false); }
  }, [session.token, notify]);
  useEffect(() => { void load(); }, [load]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    setBusy(true);
    const data = new FormData(form);
    try {
      await api.createRequest(session.token, {
        cihazId: Number(data.get("cihazId")),
        arizaAciklamasi: String(data.get("arizaAciklamasi")),
      });
      form.reset();
      notify("success", "Servis talebiniz oluşturuldu.");
      await load();
    } catch (error) { notify("error", messageOf(error)); }
    finally { setBusy(false); }
  }

  return (
    <>
      <PageTitle eyebrow="SERVİS TAKİBİ" title="Servis taleplerim" subtitle="Yeni servis talebi oluşturun ve güncel durumunu takip edin." />
      <div className="two-column request-layout">
        <Panel title="Yeni servis talebi" description="Servise göndermek istediğiniz cihazı ve arızayı belirtin.">
          {devices.length === 0 && !loading && <div className="inline-hint">Talep oluşturmadan önce Cihazlarım bölümünden cihaz ekleyin.</div>}
          <form onSubmit={submit} className="form-stack">
            <label className="field"><span>Cihaz</span><select name="cihazId" required defaultValue="" disabled={devices.length === 0}><option value="" disabled>Cihaz seçin</option>{devices.map((device) => <option value={device.id} key={device.id}>{device.marka} {device.model}</option>)}</select></label>
            <label className="field"><span>Arıza açıklaması</span><textarea name="arizaAciklamasi" rows={5} maxLength={2000} required placeholder="Cihazda karşılaştığınız sorunu açıklayın" /></label>
            <button className="button button-primary" disabled={busy || devices.length === 0}>{busy ? "Gönderiliyor..." : "Talep oluştur"} <span>→</span></button>
          </form>
        </Panel>
        <Panel title="Taleplerim" description={`${requests.length} servis talebi`}>
          {loading ? <Loading /> : requests.length === 0 ? <Empty title="Henüz servis talebiniz yok" detail="Oluşturduğunuz talepler burada listelenir." /> :
            <div className="request-list">{requests.map((request) => <RequestCard request={request} key={request.id} />)}</div>}
        </Panel>
      </div>
    </>
  );
}

function ManagerPage({ session, notify }: { session: Session; notify: (kind: "success" | "error", text: string) => void }) {
  const [requests, setRequests] = useState<ServiceRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const load = useCallback(async () => {
    try { setRequests(await api.managerRequests(session.token)); }
    catch (error) { notify("error", messageOf(error)); }
    finally { setLoading(false); }
  }, [session.token, notify]);
  useEffect(() => { void load(); }, [load]);

  async function assign(event: FormEvent<HTMLFormElement>, requestId: number) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setBusyId(requestId);
    try {
      const result = await api.assign(session.token, requestId, Number(data.get("teknikPersonelId")));
      notify("success", `Talep ${result.servisTalebiId}, teknik personele atandı.`);
      await load();
    } catch (error) { notify("error", messageOf(error)); }
    finally { setBusyId(null); }
  }

  return (
    <>
      <PageTitle eyebrow="YÖNETİCİ" title="Servis talepleri" subtitle="Tüm talepleri görüntüleyin ve teknik personel atamalarını yönetin." />
      <Panel title="Tüm talepler" description="Personel listesi API’si bulunmadığı için atamada personel ID’sini girin.">
        {loading ? <Loading /> : requests.length === 0 ? <Empty title="Gösterilecek talep yok" detail="Yeni müşteri talepleri burada görüntülenir." /> :
          <div className="manager-list">{requests.map((request) => (
            <article className="manager-card" key={request.id}>
              <div className="manager-card-main"><RequestCard request={request} />
                <form className="assign-form" onSubmit={(event) => void assign(event, request.id)}>
                  <Field label="Teknik personel ID" name="teknikPersonelId" type="number" min={1} required placeholder="Örn. 12" />
                  <button className="button button-primary button-small" disabled={busyId === request.id}>{busyId === request.id ? "Atanıyor..." : "Ata / yeniden ata"}</button>
                </form>
              </div>
            </article>
          ))}</div>}
      </Panel>
    </>
  );
}

function TechnicianPage({ session, notify }: { session: Session; notify: (kind: "success" | "error", text: string) => void }) {
  const [requests, setRequests] = useState<ServiceRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const load = useCallback(async () => {
    try { setRequests(await api.technicianRequests(session.token)); }
    catch (error) { notify("error", messageOf(error)); }
    finally { setLoading(false); }
  }, [session.token, notify]);
  useEffect(() => { void load(); }, [load]);

  async function saveRepair(event: FormEvent<HTMLFormElement>, requestId: number) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    setBusyId(requestId);
    try {
      await api.createRepair(session.token, requestId, {
        arizaTespit: String(data.get("arizaTespit")),
        yapilanIslem: String(data.get("yapilanIslem")),
        maliyet: Number(data.get("maliyet")),
      });
      form.reset();
      notify("success", "Onarım bilgileri kaydedildi.");
    } catch (error) { notify("error", messageOf(error)); }
    finally { setBusyId(null); }
  }

  async function updateStatus(event: FormEvent<HTMLFormElement>, requestId: number) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    setBusyId(requestId);
    try {
      await api.updateStatus(session.token, requestId, String(data.get("yeniDurum")) as ServiceStatus, String(data.get("aciklama")));
      notify("success", "Servis durumu güncellendi.");
      await load();
    } catch (error) { notify("error", messageOf(error)); }
    finally { setBusyId(null); }
  }

  return (
    <>
      <PageTitle eyebrow="TEKNİK PERSONEL" title="Atanan işler" subtitle="Yalnızca size atanmış servis talepleri ve işlem araçları." />
      {loading ? <Panel><Loading /></Panel> : requests.length === 0 ? <Panel><Empty title="Atanmış servis talebi yok" detail="Yönetici tarafından atanan talepler burada görünür." /></Panel> :
        <div className="technician-list">{requests.map((request) => (
          <Panel key={request.id} title={request.talepNo} description={`Talep tarihi: ${formatDate(request.talepTarihi)}`}>
            <div className="tech-request-summary"><div><span className="eyebrow">ARIZA AÇIKLAMASI</span><p>{request.arizaAciklamasi}</p></div><StatusBadge status={request.durum} /></div>
            {request.durum === "ONARIMDA" && <form className="repair-form" onSubmit={(event) => void saveRepair(event, request.id)}>
              <div className="section-subtitle"><strong>Onarım bilgisi</strong><span>Yalnızca ONARIMDA durumunda eklenebilir.</span></div>
              <Field label="Arıza tespiti" name="arizaTespit" required maxLength={2000} placeholder="Tespit edilen arıza" />
              <Field label="Yapılan işlem" name="yapilanIslem" required maxLength={2000} placeholder="Gerçekleştirilen onarım" />
              <Field label="Maliyet (₺)" name="maliyet" type="number" min={0} step="0.01" required placeholder="0.00" />
              <button className="button button-secondary button-small" disabled={busyId === request.id}>{busyId === request.id ? "Kaydediliyor..." : "Onarım kaydet"}</button>
            </form>}
            <form className="status-form" onSubmit={(event) => void updateStatus(event, request.id)}>
              <label className="field"><span>Yeni durum</span><select name="yeniDurum" required defaultValue=""><option value="" disabled>Durum seçin</option>{statuses.map((status) => <option value={status.value} key={status.value}>{status.label}</option>)}</select></label>
              <label className="field"><span>Açıklama (isteğe bağlı)</span><input name="aciklama" maxLength={1000} placeholder="Durum değişikliği notu" /></label>
              <button className="button button-primary button-small" disabled={busyId === request.id}>{busyId === request.id ? "Güncelleniyor..." : "Durumu güncelle"}</button>
            </form>
          </Panel>
        ))}</div>}
    </>
  );
}

function RequestCard({ request }: { request: ServiceRequest }) {
  return (
    <div className="request-card">
      <div className="request-card-top"><div><strong>{request.talepNo}</strong><span className="request-date">{formatDate(request.talepTarihi)}</span></div><StatusBadge status={request.durum} /></div>
      <p className="request-description">{request.arizaAciklamasi}</p>
      <div className="request-meta"><span>Cihaz #{request.cihazId}</span><span>Son güncelleme: {formatDate(request.sonGuncellemeTarihi)}</span></div>
    </div>
  );
}

function StatusBadge({ status }: { status: ServiceStatus }) {
  return <span className={`status-badge status-${status.toLowerCase()}`}><span />{statusNames[status] ?? status}</span>;
}

function PageTitle({ eyebrow, title, subtitle }: { eyebrow: string; title: string; subtitle: string }) {
  return <div className="page-title"><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p className="muted">{subtitle}</p></div>;
}

function Panel({ title, description, children }: { title?: string; description?: string; children: ReactNode }) {
  return <section className="panel">{(title || description) && <div className="panel-heading">{title && <h2>{title}</h2>}{description && <p>{description}</p>}</div>}{children}</section>;
}

function Field(props: {
  label: string; name: string; type?: string; placeholder?: string; required?: boolean; autoComplete?: string;
  min?: number; minLength?: number; maxLength?: number; step?: string;
}) {
  return <label className="field"><span>{props.label}</span><input
    name={props.name} type={props.type ?? "text"} placeholder={props.placeholder}
    required={props.required} autoComplete={props.autoComplete} min={props.min}
    minLength={props.minLength} maxLength={props.maxLength} step={props.step}
  /></label>;
}

function Notice({ kind, text, onClose }: { kind: "success" | "error"; text: string; onClose?: () => void }) {
  return <div className={`notice notice-${kind}`} role={kind === "error" ? "alert" : "status"}><span>{kind === "success" ? "✓" : "!"}</span><div>{text}</div>{onClose && <button aria-label="Mesajı kapat" onClick={onClose}>×</button>}</div>;
}

function Empty({ title, detail }: { title: string; detail: string }) {
  return <div className="empty-state"><span>◌</span><strong>{title}</strong><p>{detail}</p></div>;
}

function Loading() {
  return <div className="loading-state"><span className="spinner" /> Yükleniyor...</div>;
}

function roleLabel(role: Role): string {
  return role === "MUSTERI" ? "Müşteri" : role === "YONETICI" ? "Yönetici" : "Teknik personel";
}

function messageOf(error: unknown): string {
  return error instanceof Error ? error.message : "Beklenmeyen bir hata oluştu.";
}

export default App;
