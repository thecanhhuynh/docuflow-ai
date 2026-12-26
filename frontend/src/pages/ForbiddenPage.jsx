import AppHeader from "../components/AppHeader.jsx";

function ForbiddenPage({ user, currentPath, onNavigate, onLogout }) {
  return (
    <div className="dashboard">
      <AppHeader
        user={user}
        currentPath={currentPath}
        onNavigate={onNavigate}
        onLogout={onLogout}
        subtitle="Kiểm soát truy cập (RBAC)"
      />

      <section className="panel forbidden-panel">
        <div className="forbidden-code">403</div>
        <h2>Không có quyền truy cập</h2>
        <p className="panel-subtitle">
          Trang quản trị chỉ dành cho tài khoản có vai trò <strong>ADMIN</strong>. Tài khoản hiện tại của bạn đang có vai trò <strong>{user.role}</strong>.
        </p>
        <button
          type="button"
          className="btn btn-primary"
          style={{ marginTop: 20 }}
          onClick={() => onNavigate("/dashboard")}
        >
          Quay về Dashboard
        </button>
      </section>
    </div>
  );
}

export default ForbiddenPage;
