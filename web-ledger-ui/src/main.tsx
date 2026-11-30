import React from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.tsx';
import './index.css';

class LedgerErrorBoundary extends React.Component<
  { children: React.ReactNode },
  { error: Error | null }
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { error: null };
  }

  static getDerivedStateFromError(error: Error) {
    return { error };
  }

  render() {
    if (this.state.error) {
      return (
        <div className="min-h-screen bg-[#151A20] text-[#EAE5DA] flex items-center justify-center p-6 font-sans">
          <div className="max-w-lg w-full rounded-lg border border-[#C89B54]/40 bg-[#1D242C] p-6 space-y-4 shadow-xl">
            <h1 className="text-lg font-semibold text-[#E5C27A]">
              Realmforge Ledger Encountered a Render Error
            </h1>
            <p className="text-xs font-mono text-[#F4A6A6] bg-[#11161C] p-3 rounded border border-[#96302D]/40 break-words">
              {this.state.error.message || String(this.state.error)}
            </p>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="px-4 py-2 text-xs font-semibold rounded bg-[#C89B54] text-[#151A20] hover:bg-[#D9AE68]"
            >
              Reload Ledger
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}

createRoot(document.getElementById('root')!).render(
  <LedgerErrorBoundary>
    <App />
  </LedgerErrorBoundary>,
);
