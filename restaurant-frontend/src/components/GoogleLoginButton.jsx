
import { useEffect, useRef } from "react";
import { useNavigate } from "react-router-dom";
import api from "../api/axios";

const GOOGLE_CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID;

export default function GoogleLoginButton() {
    const buttonRef = useRef(null);
    const navigate = useNavigate();

    useEffect(() => {
        let active = true;

        const renderGoogleButton = () => {
            if (!active || !window.google || !buttonRef.current) {
                return false;
            }

            buttonRef.current.innerHTML = "";

            window.google.accounts.id.initialize({
                client_id: GOOGLE_CLIENT_ID,
                callback: async (response) => {
                    try {
                        await api.post("/api/auth/google", {
                            credential: response.credential,
                        });

                        navigate("/restaurant");
                    } catch (error) {
                        console.error("Google login failed:", error);
                        alert("Google login failed.");
                    }
                },
            });

            window.google.accounts.id.renderButton(buttonRef.current, {
                theme: "outline",
                size: "large",
                text: "continue_with",
                shape: "rectangular",
                width: 240,
            });

            return true;
        };

        if (!GOOGLE_CLIENT_ID) {
            console.error("VITE_GOOGLE_CLIENT_ID is missing");
            return;
        }

        if (!renderGoogleButton()) {
            const script = document.querySelector(
                'script[src="https://accounts.google.com/gsi/client"]'
            );

            if (script) {
                script.addEventListener("load", renderGoogleButton);
            }

            return () => {
                active = false;
                script?.removeEventListener("load", renderGoogleButton);
            };
        }

        return () => {
            active = false;
        };
    }, [navigate]);

    return <div ref={buttonRef}></div>;
}
