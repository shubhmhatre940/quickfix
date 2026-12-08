import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import App from './App';

describe('Customer Tracking minimal scaffold', () => {
  it('renders TEST MODE banner and booking-scoped placeholder on /track/:token', () => {
    render(
      <MemoryRouter initialEntries={['/track/demo-token']}>
        <App />
      </MemoryRouter>
    );

    expect(screen.getByRole('heading', { name: /quickfix live tracking/i })).toBeInTheDocument();
    expect(screen.getByText(/test mode \/ placeholder/i)).toBeInTheDocument();
    expect(screen.getByText(/booking-scoped signed tracking links/i)).toBeInTheDocument();
  });
});
