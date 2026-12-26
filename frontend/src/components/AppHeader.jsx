import { useState } from "react";
import { getRoleLabel, getTierLabel } from "../constants/labels.js";
import ConfirmDialog from "./ConfirmDialog.jsx";

function AppHeader({ user, currentPath, onNavigate, onLogout, wsConnected, subtitle }) {
  const [confirmLogout, setConfirmLogout] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const isAdmin = user?.role === "ADMIN";
  const initials = (user?.fullName || user?.email || "U").slice(0, 2).toUpperCase();

  const handleConfirmLogout = async () => {
    setLoggingOut(true);
    try {
      await onLogout();
    } finally {
      setLoggingOut(false);
      setConfirmLogout(false);
    }
  };

  return (
    <>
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
                    (wsConnected ? "Cập nhật trực tiếp đang bật" : "Đang kết nối lại...")}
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
              Trang chính
            </button>
            {isAdmin && (
              <>
                <button
                  type="button"
                  className={`nav-link ${currentPath === "/admin/jobs" ? "active" : ""}`}
                  onClick={() => onNavigate("/admin/jobs")}
                >
                  Quản lý tài liệu
                </button>
                <button
                  type="button"
                  className={`nav-link ${currentPath === "/admin/dlq" ? "active" : ""}`}
                  onClick={() => onNavigate("/admin/dlq")}
                >
                  Cần xử lý lại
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
                {isAdmin ? `${getRoleLabel(user.role)} · ` : ""}
                <span className={`tier-inline tier-${user.tier}`}>{getTierLabel(user.tier)}</span>
              </div>
            </div>
          </div>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => setConfirmLogout(true)}
          >
            Đăng xuất
          </button>
        </div>
      </header>

      <ConfirmDialog
        open={confirmLogout}
        title="Đăng xuất khỏi DocuFlow AI?"
        message="Bạn sẽ cần đăng nhập lại để tiếp tục theo dõi và phân tích tài liệu."
        confirmLabel="Đăng xuất"
        cancelLabel="Ở lại"
        variant="danger"
        loading={loggingOut}
        onConfirm={handleConfirmLogout}
        onCancel={() => setConfirmLogout(false)}
      />
    </>
  );
}

export default AppHeader;
