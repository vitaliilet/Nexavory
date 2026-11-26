import React, { useEffect, useMemo, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { api, setSession, session, Tokens } from './api';
import './style.css';

type Row = Record<string, any>;
type Field = {
  key: string;
  label: string;
  type?: string;
  options?: { value: string; label: string }[];
  initial?: string;
  step?: string;
};

type ProfileSummary = {
  email: string;
  nickname: string;
  initials: string;
  totalUsdBalance: number;
  walletUsd: number;
  walletUah: number;
  walletEur: number;
  portfolioValue: number;
  portfolioChange: number;
  unreadNotifications: number;
};

const money = (n: any, c = 'USD') =>
  new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: c || 'USD',
    maximumFractionDigits: 2,
  }).format(Number(n || 0));

const num = (n: any) =>
  Number(n || 0).toLocaleString('en-US', { maximumFractionDigits: 8 });

const date = (x: any) => (x ? new Date(x).toLocaleString() : '—');
const cap = (s: string) => (s ? s[0].toUpperCase() + s.slice(1) : '');
const opts = (a: string[]) => a.map((value) => ({ value, label: value }));
const field = (
  key: string,
  label: string,
  type = 'text',
  initial = '',
  step = '0.01',
): Field => ({ key, label, type, initial, step });
const select = (key: string, label: string, options: Field['options']): Field => ({
  key,
  label,
  options,
});
const uid = () => crypto.randomUUID();

const paths: [string, string][] = [
  ['Overview', '◈'],
  ['Wallets', '▣'],
  ['Market', '⌁'],
  ['Portfolio', '◉'],
  ['Orders & alerts', '◎'],
  ['Exchange', '⇄'],
  ['Cards', '▰'],
  ['QR & Stripe', '▦'],
  ['Activity', '☷'],
  ['Notifications', '🔔'],
];

function deriveNickname(email: string) {
  const local = (email || 'demo@nexavory.com').split('@')[0] || 'demo';
  const normalized = local
    .replace(/[._-]+/g, ' ')
    .trim()
    .split(' ')
    .filter(Boolean)
    .map((part) => cap(part.toLowerCase()))
    .join(' ');
  return normalized || 'Demo User';
}

function deriveInitials(name: string) {
  const parts = name.split(' ').filter(Boolean);
  if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
  return name.slice(0, 1).toUpperCase() || 'N';
}

function getStoredEmail() {
  return localStorage.getItem('nexa-email') || '';
}

function storeEmail(email: string) {
  localStorage.setItem('nexa-email', email);
}

function useRequestId() {
  const pending = useRef<{ payload: string; id: string } | null>(null);
  return async (path: string, body: Row) => {
    const payload = JSON.stringify([path, body]);
    if (pending.current?.payload !== payload) {
      pending.current = { payload, id: uid() };
    }
    const response = await api(path, 'POST', { ...body, requestId: pending.current.id });
    pending.current = null;
    return response;
  };
}

function useOutsideClose<T extends HTMLElement>(onClose: () => void) {
  const ref = useRef<T | null>(null);
  useEffect(() => {
    const handle = (event: MouseEvent) => {
      if (!ref.current || ref.current.contains(event.target as Node)) return;
      onClose();
    };
    document.addEventListener('mousedown', handle);
    return () => document.removeEventListener('mousedown', handle);
  }, [onClose]);
  return ref;
}

function useData(path: string, version: number, enabled = true) {
  const [data, setData] = useState<any>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    let active = true;
    let running = false;
    let timer: ReturnType<typeof setTimeout> | undefined;
    if (!enabled) return;
    const poll = ['/wallets', '/notifications', '/dashboard', '/portfolio',
      '/trading/orders', '/alerts', '/transactions'].includes(path.split('?')[0]);
    const interval = path === '/portfolio' || path === '/dashboard' ? 60000 : 15000;

    const schedule = () => {
      if (active && poll) timer = setTimeout(() => {
        if (document.visibilityState === 'visible') void load(false);
        else schedule();
      }, interval);
    };
    const load = async (initial: boolean) => {
      if (!active || running) return;
      running = true;
      if (timer !== undefined) clearTimeout(timer);
      if (initial) {
        setLoading(true);
        setError('');
        setData(null);
      }
      try {
        const value = await api(path);
        if (active) { setData(value); setError(''); }
      } catch (e: any) {
        if (active && initial) setError(e.message);
      } finally {
        running = false;
        if (active) {
          if (initial) setLoading(false);
          schedule();
        }
      }
    };
    const onVisible = () => {
      if (poll && document.visibilityState === 'visible') void load(false);
    };
    void load(true);
    if (poll) {
      window.addEventListener('focus', onVisible);
      document.addEventListener('visibilitychange', onVisible);
    }
    return () => {
      active = false;
      if (timer !== undefined) clearTimeout(timer);
      window.removeEventListener('focus', onVisible);
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [path, version, enabled]);

  return { data, error, loading };
}

function Panel({ title, sub, children, action }: any) {
  return (
    <section className="panel">
      <div className="panel-head">
        <div>
          <h2>{title}</h2>
          {sub && <p>{sub}</p>}
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}

function Empty({ text = 'Nothing here yet.' }: any) {
  return <div className="empty">{text}</div>;
}

function State({ q, children }: any) {
  if (q.loading) return <div className="empty">Loading…</div>;
  if (q.error) return <div className="error">{q.error}</div>;
  if (q.data == null) return <Empty />;
  return children(q.data);
}

function Table({ rows = [], cols }: { rows?: Row[]; cols: [string, (r: Row) => React.ReactNode][] }) {
  return rows.length ? (
    <div className="tablewrap">
      <table>
        <thead>
          <tr>{cols.map(([h], i) => <th key={i}>{h}</th>)}</tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={r.id || r.coinId || i}>
              {cols.map(([_, f], j) => <td key={j}>{f(r)}</td>)}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  ) : (
    <Empty />
  );
}

function Form({
  fields,
  submit,
  label = 'Continue',
  onSuccess,
  resetToken,
}: {
  fields: Field[];
  submit: (d: Row) => Promise<any>;
  label?: string;
  onSuccess?: (r: any) => void;
  resetToken?: string | number;
}) {
  const [vals, setVals] = useState<Row>({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [ok, setOk] = useState(false);
  const lock = useRef(false);

  useEffect(() => {
    setVals({});
    setBusy(false);
    setError('');
    setOk(false);
  }, [resetToken]);

  return (
    <form
      className="form"
      onSubmit={async (e) => {
        e.preventDefault();
        if (lock.current) return;
        lock.current = true;
        setBusy(true);
        setError('');
        setOk(false);
        try {
          const data: Row = {};
          for (const f of fields) {
            const v = vals[f.key] ?? f.initial ?? f.options?.[0]?.value ?? '';
            data[f.key] = f.type === 'number' ? Number(v) : v;
          }
          const result = await submit(data);
          setOk(true);
          onSuccess?.(result);
        } catch (e: any) {
          setError(e.message);
        } finally {
          lock.current = false;
          setBusy(false);
        }
      }}
    >
      {fields.map((f) => (
        <label key={f.key}>
          {f.label}
          {f.options ? (
            <select
              required
              value={vals[f.key] ?? f.options[0]?.value ?? ''}
              onChange={(e) => setVals({ ...vals, [f.key]: e.target.value })}
            >
              {!f.options.length && <option value="">No options available</option>}
              {f.options.map((o) => (
                <option key={o.value} value={o.value}>
                  {o.label}
                </option>
              ))}
            </select>
          ) : (
            <input
              required
              type={f.type || 'text'}
              step={f.type === 'number' ? f.step : undefined}
              min={f.type === 'number' ? f.step : undefined}
              value={vals[f.key] ?? f.initial ?? ''}
              onChange={(e) => setVals({ ...vals, [f.key]: e.target.value })}
            />
          )}
        </label>
      ))}
      {error && <div className="error">{error}</div>}
      {ok && <div className="success">Request successful.</div>}
      <button className="primary" disabled={busy}>
        {busy ? 'Processing…' : label}
      </button>
    </form>
  );
}

function CoinIcon({ coin }: { coin: Row }) {
  const [failed, setFailed] = useState(false);
  useEffect(() => setFailed(false), [coin.image]);
  return <span className={'coin-logo coin-'+coin.id}>{coin.image && !failed ? <img src={coin.image} alt="" onError={() => setFailed(true)} /> : <span>{coin.id === 'bitcoin' ? '₿' : coin.id === 'ethereum' ? '♦' : String(coin.symbol || '?').slice(0, 3).toUpperCase()}</span>}</span>;
}
function Change({ value }: { value: any }) {
  if (value == null || !Number.isFinite(Number(value))) return <span className="muted">—</span>;
  const n = Number(value);
  return <span className={'change-tag '+(n >= 0 ? 'green' : 'red')}>{n >= 0 ? '↗ +' : '↘ '}{n.toFixed(2)}%</span>;
}
function Chart({ points: rawPoints = [] }: any) {
  const points = (Array.isArray(rawPoints) ? rawPoints : Array.isArray(rawPoints?.prices) ? rawPoints.prices : Array.isArray(rawPoints?.points) ? rawPoints.points : []).filter((p: Row) => p && Number.isFinite(Number(p.price)) && Number.isFinite(Number(p.timestamp)));
  if (points.length < 2) return <Empty text="Chart data unavailable" />;
  const y = points.map((p: Row) => Number(p.price));
  const lo = Math.min(...y);
  const hi = Math.max(...y);
  const span = hi - lo || 1;
  const coords = y
    .map((v: number, i: number) => `${(i / (y.length - 1)) * 760},${15 + ((hi - v) / span) * 160}`)
    .join(' ');
  return (
    <div className="chart">
      <div className="chart-labels">
        <span>{money(hi)}</span>
        <span>{money(lo)}</span>
      </div>
      <svg viewBox="0 0 760 200" role="img" aria-label="Historical coin prices">
        <defs>
          <linearGradient id="fill" x1="0" x2="0" y1="0" y2="1">
            <stop stopColor="var(--chart-accent)" stopOpacity=".25" />
            <stop offset="1" stopColor="var(--chart-accent)" stopOpacity="0" />
          </linearGradient>
        </defs>
        {[20, 70, 120, 170].map((v) => (
          <line key={v} x1="0" x2="760" y1={v} y2={v} stroke="var(--line)" strokeDasharray="4 6" />
        ))}
        <polygon points={`0,200 ${coords} 760,200`} fill="url(#fill)" />
        <polyline points={coords} fill="none" stroke="var(--chart-accent)" strokeWidth="2.5" vectorEffect="non-scaling-stroke" />
      </svg>
      <div className="spread muted">
        <span>{new Date(points[0].timestamp).toLocaleDateString()}</span>
        <span>{new Date(points[points.length - 1].timestamp).toLocaleDateString()}</span>
      </div>
    </div>
  );
}

function Brand({ collapsed = false }: { collapsed?: boolean }) {
  return (
    <div className="brand">
      <div className="mark">N</div>
      <span className={collapsed ? 'sidebar-text' : ''}>
        nexavory<span className="dot">.</span>
      </span>
    </div>
  );
}

function ProfileCard({ profile, compact = false }: { profile: ProfileSummary; compact?: boolean }) {
  return (
    <div className={`workspace ${compact ? 'compact' : ''}`}>
      <span className="avatar">{profile.initials}</span>
      <div className="sidebar-text workspace-body">
        <b>{profile.nickname}</b>
        <small>{profile.email || 'demo@nexavory.com'}</small>
        {!compact && (
          <div className="workspace-stats">
            <span>{money(profile.totalUsdBalance)}</span>
            <strong className={profile.portfolioChange >= 0 ? 'green' : 'red'}>
              {profile.portfolioChange >= 0 ? '▲ ' : '▼ '}
              {money(Math.abs(profile.portfolioChange))}
            </strong>
          </div>
        )}
      </div>
    </div>
  );
}

function NotificationMenu({
  notices,
  openInbox,
  markRead,
}: {
  notices: Row[];
  openInbox: () => void;
  markRead: (id: string) => void;
}) {
  const latest = notices.slice(0, 5);
  return (
    <div className="popover-menu">
      <div className="popover-head">
        <strong>Notifications</strong>
        <button className="link" onClick={openInbox}>Open inbox</button>
      </div>
      {!latest.length && <Empty text="No notifications yet." />}
      {latest.map((n) => (
        <div key={n.id} className={`mini-notice ${!n.readAt ? 'unread' : ''}`}>
          <div className="notice-icon">🔔</div>
          <div className="mini-notice-body" onClick={openInbox}>
            <b>{n.kind?.replaceAll('_', ' ') || 'Notification'}</b>
            <p>{n.message}</p>
            <small>{date(n.createdAt)}</small>
          </div>
          {!n.readAt && (
            <button className="mini-mark" onClick={() => markRead(n.id)}>
              Mark read
            </button>
          )}
        </div>
      ))}
    </div>
  );
}

function Auth({ done }: { done: (email: string) => void }) {
  const [register, setRegister] = useState(false);
  return (
    <div className="auth">
      <div className="auth-art">
        <Brand />
        <span className="eyebrow">YOUR FINANCIAL UNIVERSE</span>
        <h1>
          Money moves.
          <br />
          <em>Move smarter.</em>
        </h1>
        <p>One place for your digital wallets, markets and everyday finances.</p>
        <div className="orb" />
        <div className="art-card">
          <small>NEXAVORY / VIRTUAL</small>
          <h2>•••• &nbsp; •••• &nbsp; ••••</h2>
          <span>DEMO ACCOUNT</span>
        </div>
        <small className="art-footer">Simulation environment · No real money</small>
      </div>
      <div className="auth-main">
        <div className="auth-box">
          <span className="eyebrow">SECURE ACCESS</span>
          <h1>{register ? 'Create account' : 'Welcome back'}</h1>
          <p className="muted">{register ? 'Start exploring Nexavory.' : 'Sign in to manage your demo finances.'}</p>
          <Form
            resetToken={String(register)}
            fields={[
              field('email', 'Email address', 'email'),
              field('password', 'Password', 'password'),
            ]}
            label={register ? 'Create account' : 'Sign in'}
            submit={async (d) => {
              const tokens = await api<Tokens>('/auth/' + (register ? 'register' : 'login'), 'POST', d);
              return { tokens, email: d.email };
            }}
            onSuccess={(result: { tokens: Tokens; email: string }) => {
              storeEmail(result.email);
              setSession(result.tokens);
              done(result.email);
            }}
          />
          <button className="link" onClick={() => setRegister(!register)}>
            {register ? 'Already registered? Sign in' : 'New to Nexavory? Create an account'}
          </button>
        </div>
      </div>
    </div>
  );
}

function App() {
  const [theme, setTheme] = useState(() => localStorage.getItem('nexa-theme') === 'light' ? 'light' : 'dark');
  useEffect(() => { document.documentElement.dataset.theme = theme; localStorage.setItem('nexa-theme', theme); }, [theme]);
  const [logged, setLogged] = useState(false);
  const [page, setPage] = useState('Overview');
  const [v, setV] = useState(0);
  const [mobile, setMobile] = useState(false);
  const [email, setEmail] = useState(getStoredEmail());
  const [notifOpen, setNotifOpen] = useState(false);

  useEffect(() => { window.scrollTo(0, 0); }, [page]);

  const notificationRef = useOutsideClose<HTMLDivElement>(() => setNotifOpen(false));

  useEffect(() => {
    const onExpired = () => setLogged(false);
    window.addEventListener('session-expired', onExpired);
    return () => window.removeEventListener('session-expired', onExpired);
  }, []);

  const walletsQ = useData('/wallets', v, logged);
  const portfolioQ = useData('/portfolio', v, logged);
  const notificationsQ = useData('/notifications', v, logged);

  const profile = useMemo<ProfileSummary>(() => {
    const wallets: Row[] = walletsQ.data || [];
    const portfolio = portfolioQ.data || { totalValue: 0, unrealizedPnl: 0 };
    const notices: Row[] = notificationsQ.data || [];
    const sumByCurrency = (currency: string) =>
      wallets
        .filter((w) => w.currency === currency)
        .reduce((sum, w) => sum + Number(w.balance || 0), 0);
    const nickname = deriveNickname(email);
    return {
      email: email || 'demo@nexavory.com',
      nickname,
      initials: deriveInitials(nickname),
      walletUsd: sumByCurrency('USD'),
      walletUah: sumByCurrency('UAH'),
      walletEur: sumByCurrency('EUR'),
      portfolioValue: Number(portfolio.totalValue || 0),
      totalUsdBalance: sumByCurrency('USD') + Number(portfolio.totalValue || 0),
      portfolioChange: Number(portfolio.unrealizedPnl || 0),
      unreadNotifications: notices.filter((n) => !n.readAt).length,
    };
  }, [email, walletsQ.data, portfolioQ.data, notificationsQ.data]);

  async function logout() {
    try {
      await api('/auth/logout', 'POST', { refreshToken: session()?.refreshToken });
    } catch {
      // ignore
    } finally {
      setSession(null);
      setLogged(false);
      setNotifOpen(false);
    }
  }

  async function markNotificationRead(id: string) {
    await api('/notifications/' + id + '/read', 'POST');
    setV((x) => x + 1);
  }

  if (!logged) {
    return (
      <Auth
        done={(userEmail) => {
          setEmail(userEmail);
          setPage('Overview');
          setLogged(true);
          setV((x) => x + 1);
        }}
      />
    );
  }

  return (
    <div className="shell">
      <aside className={mobile ? 'sidebar open' : 'sidebar'}>
        <button type="button" className="brand-home" aria-label="Go to overview" title="Overview" onClick={() => { setPage('Overview'); setMobile(false); setNotifOpen(false); window.scrollTo(0, 0); }}><Brand collapsed /></button>
        <ProfileCard profile={profile} compact />
        <div className="navlabel sidebar-text">WORKSPACE</div>
        <nav>
          {paths.map(([p, icon]) => (
            <button
              key={p}
              className={page === p ? 'active' : ''}
              onClick={() => {
                setPage(p);
                setMobile(false);
              }}
              title={p}
            >
              <span className="nav-icon">{icon}</span>
              <span className="nav-text sidebar-text">{p}</span>
            </button>
          ))}
        </nav>
        <div className="sidebottom">
          <button className="theme-switch" title={theme === 'dark' ? 'Light mode' : 'Dark mode'} aria-label={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'} onClick={() => setTheme(t => t === 'dark' ? 'light' : 'dark')}>
            <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" aria-hidden="true">{theme === 'dark' ? <><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"/></> : <path d="M20.9 13.3A9 9 0 0 1 10.7 3.1a9 9 0 1 0 10.2 10.2Z"/>}</svg>
            <span className="sidebar-text">{theme === 'dark' ? 'Light mode' : 'Dark mode'}</span>
          </button>
          <div className="sandbox sidebar-text"><i /> Sandbox mode</div>
          <button className="sidebar-signout" onClick={logout} title="Sign out" aria-label="Sign out">
            <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M10 17l5-5-5-5M15 12H3M14 3h5a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-5"/></svg>
            <span className="sidebar-text">Sign out</span>
          </button>
        </div>
      </aside>

      <main>
        <header>
          <div className="spread">
            <button className="mobile" onClick={() => setMobile(!mobile)}>☰</button>
            <span className="crumb">
              Workspace / <b>{page}</b>
            </span>
          </div>

          <div className="header-actions">

            <div className="header-pop" ref={notificationRef}>
              <button
                className="iconbtn"
                onClick={() => {
                  setNotifOpen((x) => !x);
                            }}
                aria-label="Notifications"
              >
                <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9"/><path d="M10 21h4"/></svg>
                {!!profile.unreadNotifications && <span className="icon-badge">{profile.unreadNotifications}</span>}
              </button>
              {notifOpen && (
                <NotificationMenu
                  notices={notificationsQ.data || []}
                  openInbox={() => {
                    setPage('Notifications');
                    setNotifOpen(false);
                  }}
                  markRead={(id) => {
                    markNotificationRead(id).catch(() => undefined);
                  }}
                />
              )}
            </div>

            <button className="avatar profile-btn" onClick={() => { setPage('Profile'); setNotifOpen(false); setMobile(false); }} aria-label="Open profile" title="Profile">
              {profile.initials}
            </button>
          </div>
        </header>

        <div className="content">
          <Pages
            key={page}
            page={page}
            v={v}
            refresh={() => setV((x) => x + 1)}
            go={setPage}
            profile={profile}
            logout={logout}
            profileData={{ wallets: walletsQ.data || [], portfolio: portfolioQ.data || null, notifications: notificationsQ.data || [] }}
          />
        </div>

        <footer>
          Nexavory © 2026 <span>Educational simulation · Not a real bank or exchange</span>
        </footer>
      </main>
    </div>
  );
}

function Pages({ page, v, refresh, go, profile, profileData, logout }: any) {
  const w = useData('/wallets', v);
  const m = useData('/market/prices', v, ['Overview', 'Market', 'Orders & alerts'].includes(page));
  const d = useData('/dashboard', v, page === 'Overview');

  const wallets: Row[] = w.data || [];
  const coins: Row[] = m.data || [];
  const walletOptions = wallets.map((r) => ({
    value: r.id,
    label: r.currency + ' · ' + money(r.balance, r.currency),
  }));
  const usd = walletOptions.filter((_, i) => wallets[i].currency === 'USD');
  const coinOptions = coins.map((r) => ({ value: r.id, label: r.name + ' (' + r.symbol.toUpperCase() + ')' }));

  const [coin, setCoin] = useState(() => sessionStorage.getItem('nexa-coin') || 'bitcoin');
  const [days, setDays] = useState('7');
  const [marketSearch, setMarketSearch] = useState('');
  const selectedCoin = coins.find(r => r.id === coin);
  const chooseCoin = (id: string) => { setCoin(id); sessionStorage.setItem('nexa-coin', id); };
  const chart = useData('/market/chart/' + coin + '?days=' + days, v, ['Overview', 'Market'].includes(page));

  const title = (a: string, b: string) => (
    <div className="page-title">
      <span className="eyebrow">PERSONAL FINANCE / {page.toUpperCase()}</span>
      <h1>
        {a}
        <span className="dot">.</span>
      </h1>
      <p>{b}</p>
    </div>
  );

  const depositRequest = useRequestId();
  const transferRequest = useRequestId();

  const form = (
      fs: Field[],
      p: string,
      label: string,
      transform?: (r: Row) => Row
  ) => (
      <Form
        fields={fs}
        label={label}
        submit={(r) => {
          const body = transform ? transform(r) : r;

          if (p === '/wallets/deposit') {
            return depositRequest(p, body);
          }

          if (p === '/transfers') {
            return transferRequest(p, body);
          }

          return api(p, 'POST', body);
        }}
        onSuccess={refresh}
      />
  );

  const walletField = (key = 'walletId', label = 'Wallet') => select(key, label, walletOptions);
  const amountField = field('amount', 'Amount', 'number', '', '0.01');
  const coinField = select('coinId', 'Asset', coinOptions);

  const markets = (
    <State q={m}>
      {(a: Row[]) => (
        <Table
          rows={a}
          cols={[
            ['Asset', (r) => <div className="coin"><CoinIcon coin={r} /><div><b>{r.name}</b><small>{r.symbol.toUpperCase()}</small></div></div>],
            ['Price', (r) => money(r.price)],
            ['24h', (r) => <span className={Number(r.change24h) >= 0 ? 'green' : 'red'}>{Number(r.change24h).toFixed(2)}%</span>],
            ['Updated', (r) => date(r.lastUpdated)],
          ]}
        />
      )}
    </State>
  );

  const chartPanel = (
    <Panel
      title={page === 'Market' && selectedCoin ? <span className="chart-coin"><CoinIcon coin={selectedCoin}/>{selectedCoin.name} <small>{selectedCoin.symbol.toUpperCase()}/USD</small></span> : "Market trend"}
      sub="Historical market prices"
      action={
        <div className="inline filters-inline">
          <select
            value={coin}
            onChange={(e) => {
              setCoin(e.target.value);
              sessionStorage.setItem('nexa-coin', e.target.value);
            }}
          >
            {coinOptions.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
          <select value={days} onChange={(e) => setDays(e.target.value)}>
            {['1', '7', '30', '90'].map((n) => <option key={n} value={n}>{n}d</option>)}
          </select>
        </div>
      }
    >
      {page === 'Market' && selectedCoin && <div className="chart-quote"><strong>{money(selectedCoin.price)}</strong><Change value={selectedCoin.change24h}/><small>24h change</small></div>}
      <State q={chart}>{(points: Row[]) => <Chart points={points} />}</State>
    </Panel>
  );

  if (page === 'Overview') {
    return (
      <>
        {title('Overview', 'Your financial activity, all in one place.')}
        <div className="walletgrid">
          {wallets.map((r) => (
            <div className="balance" key={r.id}>
              <div className="spread">
                <span>{r.currency} WALLET</span>
                <span>↗</span>
              </div>
              <h2>{money(r.balance, r.currency)}</h2>
              <small>Available demo balance</small>
            </div>
          ))}
          <button className="balance add" onClick={() => go('Wallets')}>
            ＋<span>Manage wallets</span>
          </button>
        </div>
        {w.error && <div className="error">{w.error}</div>}
        <div className="actions">
          {['Wallets', 'Exchange', 'Market', 'Cards', 'QR & Stripe'].map((p, i) => (
            <button key={p} onClick={() => go(p)}>
              <span>{['＋', '⇄', '⌁', '▰', '▦'][i]}</span>
              {['Add funds', 'Exchange', 'Trade crypto', 'My cards', 'Payments'][i]}
            </button>
          ))}
        </div>
        <div className="split wide">
          {chartPanel}
          <Panel title="Activity snapshot" sub="Last 30 days">
            <State q={d}>
              {(x: Row) => (
                <>
                  <div className="stat"><span>Unread notifications</span><b>{x.unreadNotifications}</b></div>
                  {x.last30Days.map((f: Row) => (
                    <div key={f.currency} className="flow">
                      <b>{f.currency}</b>
                      {['deposits', 'incoming', 'outgoing', 'cardSpending'].map((k) => (
                        <div className="stat" key={k}>
                          <span>{cap(k)}</span>
                          <b>{money(f[k], f.currency)}</b>
                        </div>
                      ))}
                    </div>
                  ))}
                </>
              )}
            </State>
          </Panel>
        </div>
        <Panel title="Market watch" sub="Live API quotes">{markets}</Panel>
        <Panel title="Spending by category">
          <State q={d}>
            {(x: Row) => (
              <Table
                rows={x.spendingByCategory}
                cols={[
                  ['Category', (r) => r.category],
                  ['Currency', (r) => r.currency],
                  ['Spent', (r) => money(r.amount, r.currency)],
                ]}
              />
            )}
          </State>
        </Panel>
      </>
    );
  }

  if (page === 'Wallets') {
    return (
      <>
        {title('Wallets', 'Create wallets, add demo funds and transfer between accounts.')}
        <State q={w}>
          {(a: Row[]) => (
            <div className="walletgrid">
              {a.map((r) => (
                <div className="balance" key={r.id}>
                  <span>{r.currency} WALLET</span>
                  <h2>{money(r.balance, r.currency)}</h2>
                  <button className="link" onClick={() => navigator.clipboard.writeText(r.id)}>Copy wallet ID ⧉</button>
                  <small className="wrap">{r.id}</small>
                </div>
              ))}
            </div>
          )}
        </State>
        <div className="three">
          <Panel title="New wallet">{form([select('currency', 'Currency', opts(['USD', 'EUR', 'UAH']))], '/wallets', 'Create wallet')}</Panel>
          <Panel title="Add demo funds">{form([walletField(), amountField], '/wallets/deposit', 'Deposit')}</Panel>
          <Panel title="Send money">{form([walletField('fromWalletId', 'From wallet'), field('toWalletId', 'Recipient wallet UUID'), amountField], '/transfers', 'Send transfer')}</Panel>
        </div>
      </>
    );
  }

  if (page === 'Market') {
    return (
      <>
        {title('Crypto market', 'Explore market prices and simulate trades.')}
        <div className="market-section-label"><strong>Market highlights</strong><small>24h price changes · USD</small></div>
        <State q={m}>{(items: Row[]) => <div className="market-highlights">{items.slice(0,4).map(r => <button key={r.id} className={'market-tile '+(coin === r.id ? 'selected' : '')} onClick={() => chooseCoin(r.id)} aria-pressed={coin === r.id}><div className="market-tile-top"><CoinIcon coin={r}/><div><b>{r.name}</b><small>{r.symbol.toUpperCase()}</small></div><span className="market-arrow">↗</span></div><div className="market-tile-price"><strong>{money(r.price)}</strong><Change value={r.change24h}/></div></button>)}</div>}</State>
        <div className="split wide market-main">
          {chartPanel}
          <Panel title="Quick trade" sub="Virtual USD balance only">
            <TradeForm usd={usd} co={coinOptions} refresh={refresh} selectedCoin={coin} />
          </Panel>
        </div>
        <Panel title="All assets" sub="Select an asset to view its chart." action={<input className="market-search" aria-label="Search assets" placeholder="Search coins…" value={marketSearch} onChange={e => setMarketSearch(e.target.value)}/> }><State q={m}>{(a: Row[]) => <Table rows={a.filter(r => (r.name+' '+r.symbol).toLowerCase().includes(marketSearch.toLowerCase().trim()))} cols={[
          ['Asset', r => <button className="coin coin-select" onClick={() => chooseCoin(r.id)}><CoinIcon coin={r}/><div><b>{r.name}</b><small>{r.symbol.toUpperCase()}</small></div></button>],
          ['Price', r => money(r.price)], ['24h change', r => <Change value={r.change24h}/>], ['Market cap', r => r.marketCap == null ? '—' : new Intl.NumberFormat('en-US',{style:'currency',currency:'USD',notation:'compact',maximumFractionDigits:2}).format(Number(r.marketCap))], ['Updated', r => date(r.lastUpdated)], ['', r => <button className="secondary" onClick={() => chooseCoin(r.id)}>View chart</button>]
        ]}/>}</State></Panel>
        <History v={v} path="/trading/history" kind="trade" />
      </>
    );
  }

  if (page === 'Portfolio') return <Portfolio v={v} />;
  if (page === 'Orders & alerts') return <Automation v={v} usd={usd} co={coinOptions} refresh={refresh} />;
  if (page === 'Exchange') return <Exchange v={v} wo={walletOptions} refresh={refresh} />;
  if (page === 'Cards') return <Cards v={v} wo={walletOptions} wallets={wallets} refresh={refresh} />;
  if (page === 'QR & Stripe') return <Payments wo={walletOptions} refresh={refresh} />;
  if (page === 'Activity') {
    return (
      <>
        {title('Activity', 'Review your wallet, trading and card history.')}
        <History v={v} path="/transactions" kind="wallet" />
        <History v={v} path="/trading/history" kind="trade" />
        <History v={v} path="/cards/payments" kind="card" />
      </>
    );
  }
  if (page === 'Profile') return <ProfilePage profile={profile} data={profileData} logout={logout} onBack={() => go('Overview')} />;
  return <Notifications v={v} refresh={refresh} />;
}

function Heading({ a, b }: any) {
  return (
    <div className="page-title">
      <span className="eyebrow">PERSONAL FINANCE</span>
      <h1>{a}<span className="dot">.</span></h1>
      <p>{b}</p>
    </div>
  );
}

function ProfilePage({ profile, data, logout, onBack }: { profile: ProfileSummary; data: { wallets: Row[]; portfolio: any; notifications: Row[] }; logout: () => void; onBack: () => void }) {
  const wallets = data.wallets || [];
  const portfolio = data.portfolio || { assets: [] };
  return (
    <>
      <div className="profile-heading">
        <Heading a="Profile" b="A quick overview of your identity, balances and portfolio performance." />
        <button type="button" className="secondary back-home" onClick={onBack}><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="m12 19-7-7 7-7M5 12h14"/></svg>Back to overview</button>
      </div>
      <div className="profile-layout">
        <Panel title="Account profile" sub="Main information about this demo user." action={<button className="secondary" onClick={logout}>Sign out</button>}>
          <div className="profile-hero">
            <span className="avatar xl">{profile.initials}</span>
            <div>
              <h3>{profile.nickname}</h3>
              <p>{profile.email}</p>
            </div>
          </div>
          <div className="profile-grid">
            <div className="profile-stat-card"><span>USD balance + crypto</span><strong>{money(profile.totalUsdBalance)}</strong><small>USD wallets + portfolio value</small></div>
            <div className="profile-stat-card"><span>Portfolio move</span><strong className={profile.portfolioChange >= 0 ? 'green' : 'red'}>{profile.portfolioChange >= 0 ? '+' : '-'}{money(Math.abs(profile.portfolioChange))}</strong><small>Current unrealized P/L</small></div>
            <div className="profile-stat-card"><span>Unread notifications</span><strong>{profile.unreadNotifications}</strong><small>Latest platform updates</small></div>
          </div>
        </Panel>

        <div className="three profile-metrics">
          <div className="balance"><span>USD wallets</span><h2>{money(profile.walletUsd, 'USD')}</h2></div>
          <div className="balance"><span>UAH wallets</span><h2>{money(profile.walletUah, 'UAH')}</h2></div>
          <div className="balance"><span>EUR wallets</span><h2>{money(profile.walletEur, 'EUR')}</h2></div>
        </div>

        <div className="split wide">
          <Panel title="Wallet summary">
            <Table
              rows={wallets}
              cols={[
                ['Currency', (r) => r.currency],
                ['Balance', (r) => money(r.balance, r.currency)],
                ['Wallet ID', (r) => <small className="wrap">{r.id}</small>],
              ]}
            />
          </Panel>
          <Panel title="Portfolio summary">
            {portfolio?.assets?.length ? (
              <Table
                rows={portfolio.assets}
                cols={[
                  ['Asset', (r) => cap(r.coinId)],
                  ['Quantity', (r) => num(r.quantity)],
                  ['Value', (r) => money(r.valueUsd)],
                  ['P/L', (r) => <span className={Number(r.unrealizedPnl) >= 0 ? 'green' : 'red'}>{money(r.unrealizedPnl)}</span>],
                ]}
              />
            ) : (
              <Empty text="No crypto positions yet." />
            )}
          </Panel>
        </div>
      </div>
    </>
  );
}

function TradeForm({ usd, co, refresh, selectedCoin }: any) {
  const orderedCoins = [...co].sort((a,b) => Number(b.value === selectedCoin) - Number(a.value === selectedCoin));
  const [side, setSide] = useState('BUY');
  return (
    <>
      <div className="tabs">
        {['BUY', 'SELL'].map((s) => (
          <button key={s} className={side === s ? 'chosen' : ''} onClick={() => setSide(s)}>
            {cap(s.toLowerCase())}
          </button>
        ))}
      </div>
      <Form
        resetToken={side + ":" + selectedCoin}
        fields={[
          select('walletId', 'USD wallet', usd),
          select('coinId', 'Asset', orderedCoins),
          field(side === 'BUY' ? 'usdAmount' : 'quantity', side === 'BUY' ? 'Spend (USD)' : 'Coin quantity', 'number', '', side === 'BUY' ? '0.01' : '0.00000001'),
        ]}
        submit={(r) => api('/trading/' + side.toLowerCase(), 'POST', r)}
        label={side === 'BUY' ? 'Buy crypto' : 'Sell crypto'}
        onSuccess={refresh}
      />
    </>
  );
}

function Portfolio({ v }: any) {
  const q = useData('/portfolio', v);
  return (
    <>
      <Heading a="Portfolio" b="Track your simulated positions and unrealized returns." />
      <State q={q}>
        {(x: Row) => (
          <>
            <div className="three">
              {[
                ['Market value', x.totalValue],
                ['Total cost', x.totalCost],
                ['Unrealized P/L', x.unrealizedPnl],
              ].map(([k, n]) => (
                <div className="balance" key={String(k)}>
                  <span>{k}</span>
                  <h2>{money(n)}</h2>
                </div>
              ))}
            </div>
            <Panel title="Your assets">
              <Table
                rows={x.assets}
                cols={[
                  ['Asset', (r) => cap(r.coinId)],
                  ['Quantity', (r) => num(r.quantity)],
                  ['Price', (r) => money(r.price)],
                  ['Value', (r) => money(r.valueUsd)],
                  ['Cost', (r) => money(r.costBasis)],
                  ['P/L', (r) => <span className={r.unrealizedPnl >= 0 ? 'green' : 'red'}>{money(r.unrealizedPnl)}</span>],
                ]}
              />
            </Panel>
          </>
        )}
      </State>
    </>
  );
}

function History({ v, path, kind }: any) {
  const [page, setPage] = useState(0);
  const paged = kind !== 'card';
  const q = useData(path + (paged ? '?page=' + page + '&size=20' : ''), v);
  const cols: [string, (r: Row) => React.ReactNode][] =
    kind === 'trade'
      ? [
          ['Side', (r) => r.side],
          ['Asset', (r) => cap(r.coinId)],
          ['Quantity', (r) => num(r.quantity)],
          ['Amount', (r) => money(r.usdAmount)],
          ['Realized P/L', (r) => money(r.realizedPnl)],
        ]
      : kind === 'card'
      ? [
          ['Merchant', (r) => r.merchant],
          ['Category', (r) => r.category],
          ['Amount', (r) => money(r.amount, r.currency)],
        ]
      : [
          ['Type', (r) => r.kind],
          ['Amount', (r) => money(r.amount, r.currency)],
          ['From', (r) => <small className="wrap">{r.senderId || 'Deposit'}</small>],
          ['To', (r) => <small className="wrap">{r.recipientId}</small>],
        ];

  return (
    <Panel title={kind === 'trade' ? 'Trade history' : kind === 'card' ? 'Card payments' : 'Wallet transactions'}>
      <State q={q}>
        {(x: any) => (
          <>
            <Table rows={paged ? x.items : x} cols={[...cols, ['Date', (r) => date(r.createdAt)]]} />
            {paged && (
              <div className="pagination">
                <button disabled={!page} onClick={() => setPage(page - 1)}>Previous</button>
                <span>Page {page + 1}</span>
                <button disabled={x.items.length < 20} onClick={() => setPage(page + 1)}>Next</button>
              </div>
            )}
          </>
        )}
      </State>
    </Panel>
  );
}

function Action({ run, label, refresh }: any) {
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');
  return (
    <>
      <button
        className="secondary"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          setErr('');
          try {
            await run();
            refresh?.();
          } catch (e: any) {
            setErr(e.message);
          } finally {
            setBusy(false);
          }
        }}
      >
        {busy ? '…' : label}
      </button>
      {err && <small className="red">{err}</small>}
    </>
  );
}

function Automation({ v, usd, co, refresh }: any) {
  const orders = useData('/trading/orders', v);
  const alerts = useData('/alerts', v);
  return (
    <>
      <Heading a="Orders & alerts" b="Automate simulated trades and monitor target prices." />
      <div className="split">
        <Panel title="Create limit order">
          <Form
            fields={[
              select('walletId', 'USD wallet', usd),
              select('coinId', 'Asset', co),
              select('side', 'Side', opts(['BUY', 'SELL'])),
              field('amount', 'Amount (USD for BUY, coins for SELL)', 'number', '', '0.00000001'),
              field('targetPrice', 'Target price (USD)', 'number', '', '0.00000001'),
            ]}
            submit={(r) => api('/trading/orders', 'POST', r)}
            label="Create order"
            onSuccess={refresh}
          />
        </Panel>
        <Panel title="Price alert">
          <Form
            fields={[
              select('coinId', 'Asset', co),
              select('direction', 'Direction', opts(['ABOVE', 'BELOW'])),
              field('targetPrice', 'Target price (USD)', 'number', '', '0.00000001'),
            ]}
            submit={(r) => api('/alerts', 'POST', r)}
            label="Create alert"
            onSuccess={refresh}
          />
        </Panel>
      </div>
      <Panel title="Orders">
        <State q={orders}>
          {(x: Row[]) => (
            <Table
              rows={x}
              cols={[
                ['Asset', (r) => r.coinId],
                ['Side', (r) => r.side],
                ['Amount', (r) => num(r.amount)],
                ['Target', (r) => money(r.targetPrice)],
                ['Status', (r) => r.status],
                ['', (r) => r.status === 'OPEN' && <Action label="Cancel" run={() => api('/trading/orders/' + r.id, 'DELETE')} refresh={refresh} />],
              ]}
            />
          )}
        </State>
      </Panel>
      <Panel title="Alerts">
        <State q={alerts}>
          {(x: Row[]) => (
            <Table
              rows={x}
              cols={[
                ['Asset', (r) => r.coinId],
                ['Direction', (r) => r.direction],
                ['Target', (r) => money(r.targetPrice)],
                ['Status', (r) => r.status],
                ['', (r) => r.status === 'OPEN' && <Action label="Cancel" run={() => api('/alerts/' + r.id, 'DELETE')} refresh={refresh} />],
              ]}
            />
          )}
        </State>
      </Panel>
    </>
  );
}

function Exchange({ v, wo, refresh }: any) {
  const rates = useData('/exchange/rates', v);
  const history = useData('/exchange/history', v);
  return (
    <>
      <Heading a="Currency exchange" b="Convert demo funds using official NBU rates." />
      <div className="split">
        <Panel title="Exchange currencies">
          <Form
            fields={[
              select('fromWalletId', 'From wallet', wo),
              select('toWalletId', 'To wallet', wo),
              field('amount', 'Amount', 'number'),
            ]}
            submit={(r) => api('/exchange', 'POST', r)}
            label="Exchange"
            onSuccess={refresh}
          />
        </Panel>
        <Panel title="Exchange rates">
          <State q={rates}>
            {(x: Row) => (
              <>
                <p className="muted">{x.source} · {x.date} · UAH per unit</p>
                {Object.entries(x.uahPerUnit).map(([k, n]) => (
                  <div className="stat" key={k}>
                    <span>{k}</span>
                    <b>{num(n)} UAH</b>
                  </div>
                ))}
              </>
            )}
          </State>
        </Panel>
      </div>
      <Panel title="Exchange history">
        <State q={history}>
          {(x: Row[]) => (
            <Table
              rows={x}
              cols={[
                ['From', (r) => money(r.amount, r.fromCurrency)],
                ['Received', (r) => money(r.received, r.toCurrency)],
                ['Rate', (r) => num(r.rate)],
                ['Date', (r) => date(r.createdAt)],
              ]}
            />
          )}
        </State>
      </Panel>
    </>
  );
}

function Cards({ v, wo, wallets, refresh }: any) {
  const pay = useRequestId();
  const q = useData('/cards', v);
  const cards: Row[] = q.data || [];
  const options = cards.map((r) => ({ value: r.id, label: r.label + ' •• ' + r.lastFour }));
  return (
    <>
      <Heading a="Virtual cards" b="Manage demo cards, spending limits and simulated purchases." />
      <State q={q}>
        {(x: Row[]) => (
          <div className="card-gallery">
            {x.map((r) => (
              <div className="card-item" key={r.id}>
              <div className="virtual">
                <div className="spread"><b>nexavory.</b><span>{r.frozen ? 'FROZEN' : 'VIRTUAL'}</span></div>
                <div className="chip" />
                <h2>•••• &nbsp; •••• &nbsp; •••• &nbsp; {r.lastFour}</h2>
                <div className="spread"><span>{r.label}</span><span>{money(r.dailyLimit, wallets.find((w: Row) => w.id === r.walletId)?.currency)} / day</span></div>
              </div>
              <div className="card-controls">
                <Action label={r.frozen ? 'Unfreeze' : 'Freeze'} run={() => api('/cards/' + r.id, 'PATCH', { frozen: !r.frozen, dailyLimit: r.dailyLimit })} refresh={refresh} />
              </div>
              </div>
            ))}
          </div>
        )}
      </State>
      <div className="three">
        <Panel title="Create virtual card">
          <Form fields={[select('walletId', 'Wallet', wo), field('label', 'Card name'), field('dailyLimit', 'Daily limit', 'number')]} submit={(r) => api('/cards', 'POST', r)} label="Create card" onSuccess={refresh} />
        </Panel>
        <Panel title="Simulate purchase">
          <Form fields={[select('cardId', 'Card', options), field('merchant', 'Merchant'), field('category', 'Category'), field('amount', 'Amount', 'number')]} submit={({ cardId, ...r }) => pay('/cards/' + cardId + '/payments', r)} label="Pay (simulation)" onSuccess={refresh} />
        </Panel>
        <Panel title="Change daily limit">
          <Form fields={[select('cardId', 'Card', options), field('dailyLimit', 'New daily limit', 'number')]} submit={({ cardId, dailyLimit }) => api('/cards/' + cardId, 'PATCH', { dailyLimit, frozen: cards.find((r) => r.id === cardId)?.frozen ?? false })} label="Update limit" onSuccess={refresh} />
        </Panel>
      </div>
      <History v={v} path="/cards/payments" kind="card" />
    </>
  );
}

function Payments({ wo, refresh }: any) {
  const createIntent = useRequestId();
  const [qr, setQr] = useState<Row | null>(null);
  const [image, setImage] = useState('');
  const [err, setErr] = useState('');
  const [preview, setPreview] = useState<Row | null>(null);
  const [stripe, setStripe] = useState<Row | null>(null);

  useEffect(() => () => { if (image) URL.revokeObjectURL(image); }, [image]);

  return (
    <>
      <Heading a="Payments" b="Create QR payment requests and test Stripe integration." />
      <div className="split">
        <Panel title="Request money" sub="Generate a QR request for another Nexavory user.">
          <Form
            fields={[select('walletId', 'Receiving wallet', wo), field('amount', 'Amount', 'number')]}
            submit={(r) => api('/qr', 'POST', r)}
            label="Generate QR"
            onSuccess={async (r) => {
              setQr(r);
              setImage('');
              setErr('');
              try {
                const svg = await api<string>('/qr/' + r.id + '/image');
                setImage(URL.createObjectURL(new Blob([svg], { type: 'image/svg+xml' })));
              } catch (e: any) {
                setErr(e.message);
              }
            }}
          />
          {qr && (
            <div className="qr">
              <b>{money(qr.amount, qr.currency)}</b>
              {image && <img src={image} alt="Payment QR code" />}
              <small className="wrap">{qr.id}</small>
              <button className="secondary" onClick={() => navigator.clipboard.writeText(qr.payload)}>Copy payment code</button>
              <small>Expires {date(qr.expiresAt)}</small>
              {err && <div className="error">{err}</div>}
            </div>
          )}
        </Panel>

        <Panel title="Pay a QR request" sub="Paste a payment code or request UUID.">
          <Form fields={[field('code', 'Payment code / UUID')]} submit={(r) => api('/qr/' + encodeURIComponent(r.code.trim().replace(/^nexavory:pay:/, '')))} label="Preview request" onSuccess={setPreview} />
          {preview && (
            <div className="preview">
              <b>{money(preview.amount, preview.currency)}</b>
              <p className="muted">Expires {date(preview.expiresAt)}</p>
              {preview.transactionId ? (
                <div className="success">Already paid</div>
              ) : (
                <Form
                  resetToken={preview.id}
                  fields={[select('fromWalletId', 'Pay from', wo)]}
                  submit={(r) => api('/qr/' + preview.id + '/pay', 'POST', r)}
                  label="Confirm payment"
                  onSuccess={(r) => {
                    setPreview({ ...preview, transactionId: r.transactionId });
                    refresh();
                  }}
                />
              )}
            </div>
          )}
        </Panel>
      </div>

      <Panel title="Stripe Sandbox" sub="Creates a test Payment Intent only. No wallet credit or real charge.">
        <Form fields={[field('amount', 'Test amount (USD)', 'number', '50')]} submit={(r) => createIntent('/payments/stripe/intent', r)} label="Create test Payment Intent" onSuccess={setStripe} />
        {stripe && (
          <div className="preview">
            <div className="stat"><span>Payment ID</span><small className="wrap">{stripe.id}</small></div>
            <div className="stat"><span>Status</span><b>{stripe.status}</b></div>
            <p className="muted">Payment confirmation is not implemented by the provided backend.</p>
          </div>
        )}
      </Panel>
    </>
  );
}

function Notifications({ v, refresh }: any) {
  const q = useData('/notifications', v);
  return (
    <>
      <Heading a="Notifications" b="Stay informed about your account and market alerts." />
      <Panel title="Inbox">
        <State q={q}>
          {(x: Row[]) => (
            <>
              {!x.length && <Empty />}
              {x.map((r) => (
                <div className={'notice ' + (!r.readAt ? 'unread' : '')} key={r.id}>
                  <div className="notice-icon">🔔</div>
                  <div>
                    <b>{r.kind.replaceAll('_', ' ')}</b>
                    <p>{r.message}</p>
                    <small>{date(r.createdAt)}</small>
                  </div>
                  {!r.readAt && <Action label="Mark read" run={() => api('/notifications/' + r.id + '/read', 'POST')} refresh={refresh} />}
                </div>
              ))}
            </>
          )}
        </State>
      </Panel>
    </>
  );
}

createRoot(document.getElementById('root')!).render(<App />);
