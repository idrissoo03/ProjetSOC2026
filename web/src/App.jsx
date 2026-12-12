import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Layout from './components/Layout.jsx';
import Vide from './components/Vide.jsx';
import Connexion from './pages/Connexion.jsx';
import TableauDeBord from './pages/TableauDeBord.jsx';
import Alertes from './pages/Alertes.jsx';
import Agenda from './pages/Agenda.jsx';
import Patients from './pages/Patients.jsx';
import Patient from './pages/Patient.jsx';
import Bilan from './pages/Bilan.jsx';
import { lireJeton, lireMedecin } from './session.js';

function Protegee({ children }) {
  const { pathname } = useLocation();
  return lireJeton() ? children : <Navigate to="/connexion" replace state={{ depuis: pathname }} />;
}

function Accueil() {
  return lireMedecin()?.role === 'GARDE' ? <Navigate to="/alertes" replace /> : <TableauDeBord />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/connexion" element={<Connexion />} />
      <Route
        element={
          <Protegee>
            <Layout />
          </Protegee>
        }
      >
        <Route index element={<Accueil />} />
        <Route path="alertes" element={<Alertes />} />
        <Route path="recommandations" element={<Navigate to="/agenda" replace />} />
        <Route path="agenda" element={<Agenda />} />
        <Route path="bilan" element={<Bilan />} />
        <Route path="patients" element={<Patients />} />
        <Route path="patients/:id" element={<Patient />} />
        <Route path="*" element={<Vide>Page introuvable.</Vide>} />
      </Route>
    </Routes>
  );
}
