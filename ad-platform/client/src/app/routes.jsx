import OperationLogs from "../features/campaigns/OperationLogs.jsx";
import SlotsPage from "../features/slots/SlotsPage.jsx";
import InterestsPage from "../features/interests/InterestsPage.jsx";
import ReportsPage from "../features/reporting/ReportsPage.jsx";
import SettlementsPage from "../features/reporting/SettlementsPage.jsx";
import AdsPage from "../features/campaigns/AdsPage.jsx";
import ProductsPage from "../features/campaigns/ProductsPage.jsx";
import { Routes, Route, Navigate, Outlet, useLocation } from "react-router-dom";
import { loginDestination } from '../authDestination.js';
import { useAuth } from "../hooks/useAuth.js";
import { roleHome } from "../constants.js";
import ProtectedRoute from "./ProtectedRoute.jsx";
import ConsoleLayout from "./ConsoleLayout.jsx";
import AuthPage from "../features/account/AuthPage.jsx";
import RegistrationAuthorizationResult from "../features/account/RegistrationAuthorizationResult.jsx";
import MerchantAuthorization from "../features/account/MerchantAuthorization.jsx";
import Dashboard from "../pages/Dashboard.jsx";
import Profile from "../features/account/Profile.jsx";
import Forbidden from "../pages/Forbidden.jsx";
import NotFound from "../pages/NotFound.jsx";
import MemberList from "../features/members/MemberList.jsx";
import MemberPage from "../features/members/MemberPage.jsx";
function PublicRoute() {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <p className="empty">正在检查登录状态…</p>;
  return user ? <Navigate replace to={loginDestination(location.state?.from, user.role)} /> : <Outlet />;
}
function Home() {
  const { user } = useAuth();
  return <Navigate replace to={roleHome[user.role]} />;
}
export default function AppRoutes() {
  return (
    <Routes>
      <Route path="/register/authorized" element={<RegistrationAuthorizationResult />} />
      <Route path="/connect" element={<MerchantAuthorization />} />
      <Route element={<PublicRoute />}>
        <Route path="/login" element={<AuthPage key="login" />} />
        <Route
          path="/register"
          element={<AuthPage key="register" register />}
        />
      </Route>
      <Route element={<ProtectedRoute />}>
        <Route path="/" element={<Home />} />
        <Route path="/forbidden" element={<Forbidden />} />
        <Route element={<ConsoleLayout />}>
          <Route path="/account" element={<Profile />} />
        </Route>
      </Route>
      <Route element={<ProtectedRoute roles={["ADMIN"]} />}>
        <Route path="/admin" element={<ConsoleLayout />}>
          <Route index element={<Dashboard />} />
          <Route path="members" element={<MemberList />} />
          <Route path="members/:id" element={<MemberPage admin />} />
          <Route path="ads" element={<AdsPage />} />
<Route path="slots" element={<SlotsPage />} />
<Route path="interests" element={<InterestsPage />} />
<Route path="reports" element={<ReportsPage />} />
<Route path="settlements" element={<SettlementsPage />} />
<Route path="logs" element={<OperationLogs />} /><Route path="*" element={<NotFound />} />
        </Route>
      </Route>
      <Route element={<ProtectedRoute roles={["ADVERTISER"]} />}>
        <Route path="/advertiser" element={<ConsoleLayout />}>
          <Route index element={<Dashboard />} />
          <Route path="products" element={<ProductsPage />} />
          <Route path="ads" element={<AdsPage />} />
<Route path="reports" element={<ReportsPage />} />
<Route path="settlements" element={<SettlementsPage />} /><Route path="*" element={<NotFound />} />
        </Route>
      </Route>
      <Route element={<ProtectedRoute roles={["PUBLISHER"]} />}>
        <Route path="/publisher" element={<ConsoleLayout />}>
          <Route index element={<Dashboard />} />
          <Route path="website" element={<MemberPage />} />
          <Route path="slots" element={<SlotsPage />} />
<Route path="reports" element={<ReportsPage />} />
<Route path="settlements" element={<SettlementsPage />} /><Route path="*" element={<NotFound />} />
        </Route>
      </Route>
      <Route element={<ProtectedRoute roles={["ADVERTISER", "PUBLISHER"]} />}>
        <Route element={<ConsoleLayout />}>
          <Route path="/membership" element={<MemberPage />} />
        </Route>
      </Route>
      <Route path="*" element={<NotFound />} />
    </Routes>
  );
}
