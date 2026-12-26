function LoginPage({ onLoginGoogle, onLoginGithub, sessionNotice }) {
  return (
    <div className="login-page">
      <div className="login-card">
        <div className="login-logo" aria-hidden="true">DF</div>
        <span className="login-badge">DocuFlow AI</span>
        <h1>Trợ lý phân tích tài liệu</h1>
        <p className="login-subtitle">
          Chấm điểm CV, rà soát hợp đồng và trích xuất thông tin hóa đơn nhanh chóng, chính xác.
        </p>

        {sessionNotice && <div className="alert-warn">{sessionNotice}</div>}

        <ul className="login-features">
          <li>Đánh giá tự động trên thang điểm 100 kèm nhận xét chi tiết</li>
          <li>Theo dõi tiến độ phân tích trực tiếp, không cần tải lại trang</li>
          <li>Ưu tiên xử lý tốc độ cao cho tài khoản gói Nâng cao</li>
        </ul>

        <div className="login-actions">
          <button type="button" className="btn btn-primary btn-lg" onClick={onLoginGithub}>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
              <path d="M12 .5C5.65.5.5 5.65.5 12c0 5.08 3.29 9.39 7.86 10.91.58.11.79-.25.79-.56v-2c-3.2.7-3.87-1.54-3.87-1.54-.52-1.33-1.28-1.69-1.28-1.69-1.05-.72.08-.7.08-.7 1.16.08 1.77 1.19 1.77 1.19 1.03 1.76 2.7 1.25 3.36.96.1-.75.4-1.25.73-1.54-2.55-.29-5.24-1.28-5.24-5.69 0-1.26.45-2.29 1.19-3.1-.12-.29-.52-1.46.11-3.05 0 0 .97-.31 3.18 1.18a11.06 11.06 0 0 1 5.8 0c2.21-1.49 3.18-1.18 3.18-1.18.63 1.59.23 2.76.11 3.05.74.81 1.19 1.84 1.19 3.1 0 4.42-2.69 5.39-5.26 5.68.41.36.78 1.06.78 2.14v3.17c0 .31.21.68.8.56A11.51 11.51 0 0 0 23.5 12C23.5 5.65 18.35.5 12 .5Z" />
            </svg>
            Tiếp tục với GitHub
          </button>

          <button type="button" className="btn btn-secondary btn-lg" onClick={onLoginGoogle}>
            <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
              <path fill="#EA4335" d="M12 10.2v3.9h5.4c-.2 1.3-1.5 3.9-5.4 3.9-3.2 0-5.9-2.7-5.9-6s2.7-6 5.9-6c1.9 0 3.1.8 3.8 1.5l2.6-2.5C16.7 3.4 14.6 2.5 12 2.5 6.8 2.5 2.5 6.8 2.5 12s4.3 9.5 9.5 9.5c5.5 0 9.1-3.9 9.1-9.3 0-.6-.1-1.1-.2-1.6H12Z" />
            </svg>
            Tiếp tục với Google
          </button>
        </div>
      </div>
    </div>
  );
}

export default LoginPage;
