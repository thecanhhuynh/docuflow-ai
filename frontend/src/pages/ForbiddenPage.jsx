import AppHeader from "../components/AppHeader.jsx";
import { getRoleLabel } from "../constants/labels.js";

function ForbiddenPage({ user, currentPath, onNavigate, onLogout }) {
  return (
    <div className="dashboard">
      <AppHeader
        user={user}
        currentPath={currentPath}
        onNavigate={onNavigate}
        onLogout={onLogout}
        subtitle="Quyền truy cập giới hạn"
      />

      <section className="panel forbidden-panel">
        <div className="forbidden-icon" aria-hidden="true">🔒</div>
        <h2>Bạn không có quyền truy cập mục này</h2>
        <p className="panel-subtitle">
          Khu vực này chỉ dành cho <strong>Quản trị viên</strong>. Tài khoản của bạn hiện đang là{" "}
          <strong>{getRoleLabel(user.role)}</strong>.
        </p>
        <button
          type="button"
          className="btn btn-primary"
          style={{ marginTop: 20 }}
          onClick={() => onNavigate("/dashboard")}
        >
          Quay về trang chính
        </button>
      </section>
    </div>
  );
}

export default ForbiddenPage;
