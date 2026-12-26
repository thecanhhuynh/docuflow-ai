function AppHeader({ user, currentPath, onNavigate, onLogout, wsConnected, subtitle }) {
  const isAdmin = user?.role === "ADMIN";
  const initials = (user?.fullName || user?.email || "U").slice(0, 2).toUpperCase();

  return (
    <header className="topbar">
      <div className="topbar-left">
        <div
          className="brand brand-clickable"
          onClick={() => onNavigate("/dashboard")}
          role="button"
          tabIndex={0}
          onKeyDown={(e) => {
            if (e.key === "Enter" || e.key === " ") onNavigate("/dashboard");
          }}
        >
          <div className="brand-logo" aria-hidden="true">DF</div>
          <div>
            <h1>DocuFlow AI</h1>
            <div className="live-indicator">
              {typeof wsConnected === "boolean" && (
                <span className={`live-dot ${wsConnected ? "online" : "offline"}`} />
              )}
              <span>
                {subtitle ||
                  (wsConnected ? "Kết nối thời gian thực" : "Đang kết nối lại...")}
              </span>
            </div>
          </div>
        </div>

        <nav className="main-nav" aria-label="Điều hướng chính">
          <button
            type="button"
            className={`nav-link ${currentPath === "/dashboard" || currentPath === "/" ? "active" : ""}`}
            onClick={() => onNavigate("/dashboard")}
          >
            Dashboard
          </button>
          {isAdmin && (
            <>
              <button
                type="button"
                className={`nav-link ${currentPath === "/admin/jobs" ? "active" : ""}`}
                onClick={() => onNavigate("/admin/jobs")}
              >
                Quản trị Jobs
              </button>
              <button
                type="button"
                className={`nav-link ${currentPath === "/admin/dlq" ? "active" : ""}`}
                onClick={() => onNavigate("/admin/dlq")}
              >
                Hàng đợi lỗi (DLQ)
              </button>
            </>
          )}
        </nav>
      </div>

      <div className="user-bar">
        <div className="user-chip">
          <div className="user-avatar" aria-hidden="true">{initials}</div>
          <div className="user-info">
            <div className="user-email">{user.fullName || user.email}</div>
            <div className="user-meta">
              {user.role === "ADMIN" ? "ADMIN · " : ""}
              <span className={`tier-inline tier-${user.tier}`}>{user.tier}</span>
            </div>
          </div>
        </div>
        <button type="button" className="btn btn-secondary btn-sm" onClick={onLogout}>
          Đăng xuất
        </button>
      </div>
    </header>
  );
}

export default AppHeader;
