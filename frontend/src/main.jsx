import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import './index.css'
import Accuracy from './pages/Accuracy.jsx'
import Build from './pages/Build.jsx'
import Check from './pages/Check.jsx'
import Home from './pages/Home.jsx'
import Pick from './pages/Pick.jsx'
import Purchase from './pages/Purchase.jsx'
import Quote from './pages/Quote.jsx'
import Share from './pages/Share.jsx'
import Upgrade from './pages/Upgrade.jsx'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/quote" element={<Quote />} />
        <Route path="/pick" element={<Pick />} />
        <Route path="/upgrade" element={<Upgrade />} />
        <Route path="/builds/:code" element={<Build />} />
        <Route path="/builds/:code/check" element={<Check />} />
        <Route path="/builds/:code/purchase" element={<Purchase />} />
        <Route path="/share/:code" element={<Share />} />
        <Route path="/accuracy" element={<Accuracy />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>,
)
