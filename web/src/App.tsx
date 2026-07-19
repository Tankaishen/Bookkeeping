import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { useAuthStore } from './stores/auth';
import MainLayout from './components/MainLayout';
import Login from './pages/Login';
import Bills from './pages/Bills';
import BillForm from './pages/BillForm';
import Trash from './pages/Trash';
import Statistics from './pages/Statistics';
import Categories from './pages/Categories';
import Ledgers from './pages/Ledgers';
import Settings from './pages/Settings';

const PrivateRoute = ({ children }: { children: React.ReactNode }) => {
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return <>{children}</>;
};

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route
          path="/"
          element={
            <PrivateRoute>
              <MainLayout />
            </PrivateRoute>
          }
        >
          <Route index element={<Navigate to="/bills" replace />} />
          <Route path="bills" element={<Bills />} />
          <Route path="bills/new" element={<BillForm />} />
          <Route path="bills/:id/edit" element={<BillForm />} />
          <Route path="trash" element={<Trash />} />
          <Route path="statistics" element={<Statistics />} />
          <Route path="categories" element={<Categories />} />
          <Route path="ledgers" element={<Ledgers />} />
          <Route path="settings" element={<Settings />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
