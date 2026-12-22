import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";
import authApi from "../services/authApi";
import progressApi from "../services/progressApi";
import tokenStore from "../services/tokenStore";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  // True until the stored token has been checked against /auth/me, so protected views
  // do not flash their signed-out state during a reload.
  const [initialising, setInitialising] = useState(Boolean(tokenStore.get()));

  const applySession = useCallback((session) => {
    tokenStore.set(session.token, session.user.id);
    setUser(session.user);
  }, []);

  const syncUser = useCallback((updatedUser) => {
    setUser((current) =>
      current ? { ...current, ...updatedUser } : updatedUser,
    );
  }, []);

  const signOut = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      // Local logout must complete even when the server has already revoked the token.
    } finally {
      progressApi.clearGuestProgress();
      tokenStore.clear();
      setUser(null);
    }
  }, []);

  // Re-establish the session on reload, and drop it the moment the API rejects it.
  useEffect(() => {
    const onExpired = () => {
      progressApi.clearGuestProgress();
      tokenStore.clear();
      setUser(null);
    };
    window.addEventListener("auth:expired", onExpired);

    return () => window.removeEventListener("auth:expired", onExpired);
  }, []);

  useEffect(() => {
    progressApi.initialize();
  }, []);

  useEffect(() => {
    if (!tokenStore.get()) {
      setInitialising(false);
      return;
    }

    let cancelled = false;
    authApi
      .me()
      .then(({ data }) => {
        if (!cancelled) {
          tokenStore.set(tokenStore.get(), data.id);
          setUser(data);
        }
      })
<<<<<<< HEAD
      .catch((error) => {
        const status = error?.response?.status
        if (status === 401 || status === 403) tokenStore.clear()
=======
      .catch(() => {
        progressApi.clearGuestProgress();
        tokenStore.clear();
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
        if (!cancelled) setUser(null);
      })
      .finally(() => {
        if (!cancelled) setInitialising(false);
      });

    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!user) return
    progressApi.onAuthenticated(user.id).catch((error) => {
      console.error('Unable to sync locally saved progress.', error)
    })
  }, [user?.id])

  const value = useMemo(
    () => ({
      user,
      initialising,
      isAuthenticated: Boolean(user),
      /** The user has an account but has not confirmed their address yet. */
      needsVerification: Boolean(user && !user.emailVerified),
      register: (payload) =>
        authApi.register(payload).then(({ data }) => data.message),
      verifyEmail: (payload) =>
        authApi.verifyEmail(payload).then(({ data }) => applySession(data)),
      resendVerification: (email) =>
        authApi.resendVerification(email).then(({ data }) => data.message),
      login: (payload) =>
        authApi.login(payload).then(({ data }) => applySession(data)),
      requestLoginOtp: (email) =>
        authApi.requestLoginOtp(email).then(({ data }) => data.message),
      verifyLoginOtp: (payload) =>
        authApi.verifyLoginOtp(payload).then(({ data }) => applySession(data)),
      requestPasswordReset: (email) =>
        authApi.forgotPassword(email).then(({ data }) => data.message),
      resetPassword: (payload) =>
        authApi.resetPassword(payload).then(({ data }) => applySession(data)),
      syncUser,
      signOut,
      refresh: () => authApi.me().then(({ data }) => {
        tokenStore.set(tokenStore.get(), data.id)
        setUser(data)
      }),
    }),
    [user, initialising, applySession, signOut, syncUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used inside an AuthProvider");
  return context;
}

export default AuthProvider;
