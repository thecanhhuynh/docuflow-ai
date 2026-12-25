import { useState } from "react";
import "./App.css";
import useAuth from "./hooks/useAuth.js";
import LoginPage from "./pages/LoginPage.jsx";
import DashboardPage from "./pages/DashboardPage.jsx";
import AdminDlqPage from "./pages/AdminDlqPage.jsx";

function App() {
  const { user, loading, loginWithGoogle, loginWithGithub, logout, refreshUser } = useAuth();
  const [activeView, setActiveView] = useState("dashboard");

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
      />
    );
  }

  const handleLogout = () => {
    setActiveView("dashboard");
    void logout();
  };

  if (activeView === "admin-dlq" && user.role === "ADMIN") {
    return (
      <AdminDlqPage
        user={user}
        onBack={() => setActiveView("dashboard")}
        onLogout={handleLogout}
      />
    );
  }

  return (
    <DashboardPage
      user={user}
      onLogout={handleLogout}
      onRefreshUser={refreshUser}
      onOpenAdminDlq={user.role === "ADMIN" ? () => setActiveView("admin-dlq") : undefined}
    />
  );
}

export default App;
