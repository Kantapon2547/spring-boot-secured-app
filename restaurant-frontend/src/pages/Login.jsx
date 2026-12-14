import { useState } from "react";
import api from "../api/axios";
import { useNavigate } from "react-router-dom";
import GoogleLoginButton from "../components/GoogleLoginButton";

export default function Login() {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const navigate = useNavigate();

  async function handleLogin(e) {
    e.preventDefault();

    try {
      const res = await api.post("/api/auth/login", {
        username,
        password,
      });

      console.log("Login OK", res.data);
      navigate("/restaurant"); // redirect after login
    } catch (err) {
      console.error("Login error:", err);
      alert("Invalid login");
    }
  }

  return (
    <div
      style={{
        minHeight: "100vh",
        display: "flex",
        justifyContent: "center",
        alignItems: "center",
      }}
    >
      <div
        style={{
          width: 320,
          padding: 24,
          border: "1px solid #ddd",
          borderRadius: 8,
          textAlign: "center",
        }}
      >
        <h2>Login</h2>

        <form
          onSubmit={handleLogin}
          style={{ display: "flex", flexDirection: "column", gap: 10 }}
        >
          <input
            type="text"
            placeholder="username"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            required
          />
          <input
            type="password"
            placeholder="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
          <button type="submit">Login</button>
        </form>

        <div style={{ margin: "20px 0", color: "#888" }}>or</div>

        <div style={{ display: "flex", justifyContent: "center" }}>
          <GoogleLoginButton />
        </div>

        <p style={{ marginTop: 20 }}>
          No account yet? <a href="/register">Register here</a>
        </p>
      </div>
    </div>
  );
}