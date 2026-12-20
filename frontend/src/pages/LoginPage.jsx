function LoginPage({ onLoginGoogle, onLoginGithub, onDemoPreview }) {
  return (
    <div className="login-page">
      <div className="login-card">
        <span className="login-badge">DocuFlow AI</span>
        <h1>AI Document Hub</h1>
        <p className="login-subtitle">
          Đăng nhập bằng tài khoản Google hoặc GitHub để nộp CV, Hợp đồng, Hóa đơn
          và theo dõi tiến độ phân tích AI.
        </p>

        <div className="login-actions">
          <button type="button" className="btn btn-primary" onClick={onLoginGoogle}>
            Sign in with Google
          </button>
          <button type="button" className="btn btn-secondary" onClick={onLoginGithub}>
            Sign in with GitHub
          </button>
          {onDemoPreview && (
            <button type="button" className="btn btn-secondary" onClick={onDemoPreview}>
              Preview Dashboard (Demo UI)
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

export default LoginPage;
