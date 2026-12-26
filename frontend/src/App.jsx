import "./App.css";
import useAuth from "./hooks/useAuth.js";
import useRouter from "./hooks/useRouter.js";
import LoginPage from "./pages/LoginPage.jsx";
import DashboardPage from "./pages/DashboardPage.jsx";
import AdminJobsPage from "./pages/AdminJobsPage.jsx";
import AdminDlqPage from "./pages/AdminDlqPage.jsx";
import ForbiddenPage from "./pages/ForbiddenPage.jsx";

function App() {
  const {
    user,
    loading,
    sessionNotice,
    loginWithGoogle,
    loginWithGithub,
    logout,
    refreshUser,
  } = useAuth();
  const { path, navigate } = useRouter();

  if (loading) {
    return (
      <div className="app-loading">
        <div className="spinner" />
        <p>Đang kiểm tra phiên đăng nhập...</p>
      </div>
    );
  }

  if (!user) {
    return (
      <LoginPage
        onLoginGoogle={loginWithGoogle}
        onLoginGithub={loginWithGithub}
        sessionNotice={sessionNotice}
      />
    );
  }

  const handleLogout = async () => {
    await logout();
    navigate("/login", { replace: true });
  };

  const isAdmin = user.role === "ADMIN";
  const isAdminRoute = path.startsWith("/admin");

  if (isAdminRoute && !isAdmin) {
    return (
      <ForbiddenPage
        user={user}
        currentPath={path}
        onNavigate={navigate}
        onLogout={handleLogout}
      />
    );
  }

  if (path === "/admin/jobs") {
    return (
      <AdminJobsPage
        user={user}
        currentPath={path}
        onNavigate={navigate}
        onLogout={handleLogout}
      />
    );
  }

  if (path === "/admin/dlq") {
    return (
      <AdminDlqPage
        user={user}
        currentPath={path}
        onNavigate={navigate}
        onLogout={handleLogout}
      />
    );
  }

  return (
    <DashboardPage
      user={user}
      currentPath={path === "/login" ? "/dashboard" : path}
      onNavigate={navigate}
      onLogout={handleLogout}
      onRefreshUser={refreshUser}
    />
  );
}

export default App;
