import { useState } from "react";
import "./App.css";
import useAuth from "./hooks/useAuth.js";
import LoginPage from "./pages/LoginPage.jsx";
import DashboardPage from "./pages/DashboardPage.jsx";
import AdminDlqPage from "./pages/AdminDlqPage.jsx";

const DEMO_USER = {
  id: 0,
  email: "demo@docuflow.ai",
  fullName: "Demo Reviewer",
  provider: "GOOGLE",
  role: "USER",
  tier: "FREE",
  dailyQuotaUsed: 2,
  dailyQuotaLimit: 5,
};

function App() {
  const { user, loading, loginWithGoogle, loginWithGithub, logout, refreshUser } = useAuth();
  const [demoMode, setDemoMode] = useState(false);
  const [activeView, setActiveView] = useState("dashboard");

  if (loading) {
    return (
      <div className="app-loading">
        <div className="spinner" />
        <p>Đang kiểm tra phiên đăng nhập...</p>
      </div>
    );
  }

  const activeUser = user || (demoMode ? DEMO_USER : null);

  if (!activeUser) {
    return (
      <LoginPage
        onLoginGoogle={loginWithGoogle}
        onLoginGithub={loginWithGithub}
        onDemoPreview={() => setDemoMode(true)}
      />
    );
  }

  const handleLogout = () => {
    setActiveView("dashboard");
    if (demoMode) {
      setDemoMode(false);
    } else {
      void logout();
    }
  };

  if (activeView === "admin-dlq" && activeUser.role === "ADMIN") {
    return (
      <AdminDlqPage
        user={activeUser}
        onBack={() => setActiveView("dashboard")}
        onLogout={handleLogout}
      />
    );
  }

  return (
    <DashboardPage
      user={activeUser}
      pollingEnabled={!demoMode}
      onLogout={handleLogout}
      onRefreshUser={demoMode ? async () => {} : refreshUser}
      onOpenAdminDlq={activeUser.role === "ADMIN" ? () => setActiveView("admin-dlq") : undefined}
    />
  );
}

export default App;
