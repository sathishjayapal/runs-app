import React from 'react';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router';
import Home from './home';
import {useAuth} from 'app/common/use-auth';

jest.mock('app/common/use-auth');

const dashboard = {
  totals: {runs: 3, totalMiles: 12.5, avgPaceMinPerMile: 9.5, longestRunMiles: 5},
  weekly: [],
  recentRuns: [],
  latestAnalysis: null,
  generatedAt: '2026-12-12T00:00:00Z',
};

function mockAuth(currentUser: object | null) {
  (useAuth as jest.Mock).mockReturnValue({currentUser, loading: false, isAdmin: () => false});
}

beforeEach(() => {
  global.fetch = jest.fn().mockResolvedValue({ok: true, json: async () => dashboard}) as unknown as typeof fetch;
});

test('shows the dashboard and a sign-in form to visitors who are not logged in', async () => {
  mockAuth(null);
  render(<MemoryRouter><Home/></MemoryRouter>);
  expect((await screen.findByRole('heading', {level: 1})).textContent).toContain("What I'm up to");
  expect(screen.getByLabelText('Sign in')).toBeTruthy();
  expect(screen.queryByText('Swagger UI')).toBeNull();
});

test('shows the same dashboard full width to logged-in users, with no sign-in form', async () => {
  mockAuth({email: 'runner@runsapp.com'});
  render(<MemoryRouter><Home/></MemoryRouter>);
  expect((await screen.findByRole('heading', {level: 1})).textContent).toContain("What I'm up to");
  expect(screen.getByText('Swagger UI')).toBeTruthy();
  expect(screen.queryByLabelText('Sign in')).toBeNull();
});
