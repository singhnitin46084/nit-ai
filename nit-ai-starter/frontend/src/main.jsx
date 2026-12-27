import React from 'react';
import ReactDOM from 'react-dom/client';
import { AuthBoundary } from './auth/AuthContext.jsx';
import { ThemeProvider } from './theme/ThemeContext.jsx';
import App from './App.jsx';
import './style.css';

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <ThemeProvider>
      <AuthBoundary>
        <App />
      </AuthBoundary>
    </ThemeProvider>
  </React.StrictMode>
);
