import { lazy, Suspense } from "react";
import { Routes, Route, Navigate, useLocation } from "react-router-dom";
import AppShell from "./components/layout/AppShell";
import LandingPage from "./pages/LandingPage";
import AlgorithmsPage from "./pages/AlgorithmsPage";
import VisualizerPage from "./pages/VisualizerPage";
import PlaygroundPage from "./pages/PlaygroundPage";
import RaceModePage from "./pages/RaceModePage";
import ChallengesPage from "./pages/ChallengesPage";
import ProgressPage from "./pages/ProgressPage";
import ProfilePage from "./pages/ProfilePage";
import ContactPage from "./pages/ContactPage";
import DesignSystemPage from "./pages/DesignSystemPage";
import Login from "./pages/Login";
import VerifyEmail from "./pages/VerifyEmail";
import ForgotPassword from "./pages/ForgotPassword";
import ResetPassword from "./pages/ResetPassword";
import NotFoundPage from "./pages/NotFoundPage";
import { useAuth } from "./context/AuthContext";
import { ROUTES } from "./config/siteLinks";
import ApiWakeupNotice from "./components/common/ApiWakeupNotice";

const ExperimentPage = lazy(() => import("./pages/ExperimentPage"));

/** RequireAuth wrapper to guard protected routes */
function RequireAuth({ children }) {
  const { isAuthenticated, initialising } = useAuth();
  const location = useLocation();
  if (initialising) {
    return (
      <p className="py-8 text-caption text-ink-muted" role="status">
        Checking your session…
      </p>
    );
  }
  return isAuthenticated ? children : <Navigate to={ROUTES.LOGIN} replace state={{ from: location }} />;
}

function App() {
  return (
<<<<<<< HEAD
    <>
      <ApiWakeupNotice />
      <Routes>
        {/* Standalone Auth Pages */}
        <Route path={ROUTES.LOGIN} element={<Login />} />
        <Route path={ROUTES.VERIFY_EMAIL} element={<VerifyEmail />} />
=======
    <Routes>
      {/* Standalone Auth Pages */}
      <Route path={ROUTES.LOGIN} element={<Login />} />
      <Route path={ROUTES.VERIFY_EMAIL} element={<VerifyEmail />} />
      <Route path={ROUTES.FORGOT_PASSWORD} element={<ForgotPassword />} />
      <Route path={ROUTES.RESET_PASSWORD} element={<ResetPassword />} />
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312

        {/* Main Application Layout Shell */}
        <Route element={<AppShell />}>
          <Route path={ROUTES.HOME} element={<LandingPage />} />
          <Route path={ROUTES.ALGORITHMS} element={<AlgorithmsPage />} />
          <Route path={ROUTES.VISUALIZER} element={<VisualizerPage />} />
          <Route path={ROUTES.PLAYGROUND} element={<PlaygroundPage />} />
          <Route path={ROUTES.RACE} element={<RaceModePage />} />
          <Route
            path={ROUTES.EXPERIMENT}
            element={
              <Suspense fallback={<p className="py-8 text-caption text-ink-muted" role="status">Loading experiment lab…</p>}>
                <ExperimentPage />
              </Suspense>
            }
          />
          <Route path={ROUTES.CHALLENGES} element={<ChallengesPage />} />
          <Route
            path={ROUTES.PROGRESS}
            element={
              <RequireAuth>
                <ProgressPage />
              </RequireAuth>
            }
          />
          <Route
            path={ROUTES.PROFILE}
            element={
              <RequireAuth>
                <ProfilePage />
              </RequireAuth>
            }
          />
          <Route path={ROUTES.CONTACT} element={<ContactPage />} />
          <Route path={ROUTES.DESIGN_SYSTEM} element={<DesignSystemPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </>
  );
}

export default App;
