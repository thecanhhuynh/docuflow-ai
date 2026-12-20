import { useState } from "react";
import "./App.css";
import useAuth from "./hooks/useAuth.js";
import LoginPage from "./pages/LoginPage.jsx";
import DashboardPage from "./pages/DashboardPage.jsx";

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

  return (
    <DashboardPage
      user={activeUser}
      pollingEnabled={!demoMode}
      onLogout={() => {
        if (demoMode) {
          setDemoMode(false);
        } else {
          void logout();
        }
      }}
      onRefreshUser={demoMode ? async () => {} : refreshUser}
    />
  );
}

export default App;
