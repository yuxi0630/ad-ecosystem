import { BrowserRouter } from "react-router-dom";
import AuthProvider from "../features/account/AuthProvider.jsx";
import AppRoutes from "./routes.jsx";
import "../styles.css";
import "../../../../shared/ui/field-focus.css";
import "../../../../shared/ui/dialog-dismiss.css";
export default function App() {
  return <BrowserRouter>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </BrowserRouter>;
}
