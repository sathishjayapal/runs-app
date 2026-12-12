import React, { useEffect, useState } from 'react';

/**
 * Public, read-only dashboard shown on the home page to visitors who are not logged in.
 *
 * Deliberately inert: no forms, no buttons, no links into the editable app. It uses plain fetch, not the
 * shared axios instance, because that instance redirects 401s to /login and a public visitor has no account.
 * Plain English strings are intentional: this is a public showcase, not part of the translated app UI.
 */

interface Totals {
  runs: number;
  totalMiles: number;
  avgPaceMinPerMile: number | null;
  longestRunMiles: number;
}
interface WeekPoint {
  weekStart: string;
  miles: number;
  runs: number;
}
interface RunRow {
  date: string;
  miles: number;
  pace: string;
}
interface LatestAnalysis {
  analyzedAt: string | null;
  totalRuns: number;
  totalMiles: number;
  summary: string;
}
interface Dashboard {
  totals: Totals;
  weekly: WeekPoint[];
  recentRuns: RunRow[];
  latestAnalysis: LatestAnalysis | null;
  generatedAt: string;
}

type DashboardState = 'loading' | 'ready' | 'error';

export function useDashboardData(): { state: DashboardState; data: Dashboard | null } {
  const [state, setState] = useState<DashboardState>('loading');
  const [data, setData] = useState<Dashboard | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    fetch('/api/public/dashboard', { signal: controller.signal, headers: { Accept: 'application/json' } })
      .then(async (response) => {
        if (!response.ok) {
          throw new Error('HTTP ' + response.status);
        }
        setData(await response.json());
        setState('ready');
      })
      .catch((error) => {
        if (error.name !== 'AbortError') {
          setState('error');
        }
      });
    return () => controller.abort();
  }, []);

  return { state, data };
}

function formatPace(minPerMile: number | null): string {
  if (minPerMile == null) {
    return '-';
  }
  const minutes = Math.floor(minPerMile);
  const seconds = Math.round((minPerMile - minutes) * 60);
  return minutes + ':' + String(seconds === 60 ? 0 : seconds).padStart(2, '0');
}

function formatDate(iso: string | null): string {
  if (!iso) {
    return '';
  }
  const d = new Date(iso);
  return isNaN(d.getTime()) ? iso : d.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
}

function StatCard({ label, value, unit }: { label: string; value: string; unit?: string }) {
  return (
    <div className="rounded-lg border border-gray-200 bg-white p-4 shadow-sm">
      <div className="text-sm text-gray-500">{label}</div>
      <div className="mt-1 text-3xl font-semibold text-gray-900">
        {value}
        {unit && <span className="ml-1 text-base font-normal text-gray-500">{unit}</span>}
      </div>
    </div>
  );
}

function WeeklyChart({ weekly }: { weekly: WeekPoint[] }) {
  const max = Math.max(1, ...weekly.map((w) => w.miles));
  return (
    <div role="img" aria-label="Miles run per week for the last 12 weeks" className="flex h-48 items-end gap-2">
      {weekly.map((w) => (
        <div key={w.weekStart} className="flex h-full flex-1 flex-col items-center justify-end">
          <div className="mb-1 text-xs text-gray-600">{w.miles > 0 ? w.miles.toFixed(1) : ''}</div>
          <div
            className="w-full rounded-t bg-blue-500"
            style={{ height: Math.max(w.miles > 0 ? 2 : 0, (w.miles / max) * 100) + '%' }}
            title={'Week of ' + w.weekStart + ': ' + w.miles.toFixed(1) + ' mi in ' + w.runs + ' run(s)'}
          />
          <div className="mt-1 text-[10px] text-gray-500">{w.weekStart.slice(5)}</div>
        </div>
      ))}
    </div>
  );
}

export default function DashboardView({ state, data }: { state: DashboardState; data: Dashboard | null }) {
  if (state === 'loading') {
    return <div className="text-gray-500">Loading dashboard…</div>;
  }
  if (state === 'error' || !data) {
    return (
      <div>
        <h2 className="text-xl font-semibold">Dashboard unavailable</h2>
        <p className="mt-2 text-gray-600">Something went wrong loading the data. Please try again in a moment.</p>
      </div>
    );
  }

  const { totals, weekly, recentRuns, latestAnalysis } = data;
  const last12Miles = weekly.reduce((sum, w) => sum + w.miles, 0);

  return (
    <div>
      <header className="mb-6">
        <h1 className="text-3xl font-semibold text-gray-900 md:text-4xl">What I&apos;m up to: running &amp; AI analysis</h1>
        <p className="mt-1 text-gray-600">
          A live, read-only view of my running data and the AI analysis built on it. Nothing on this part of the page can be changed.
        </p>
      </header>

      <section aria-label="Totals" className="mb-8 grid grid-cols-2 gap-4 md:grid-cols-4">
        <StatCard label="Runs logged" value={String(totals.runs)} />
        <StatCard label="Total distance" value={totals.totalMiles.toFixed(1)} unit="mi" />
        <StatCard label="Average pace" value={formatPace(totals.avgPaceMinPerMile)} unit="min/mi" />
        <StatCard label="Longest run" value={totals.longestRunMiles.toFixed(1)} unit="mi" />
      </section>

      <section aria-label="Latest AI analysis" className="mb-8 rounded-lg border border-gray-200 bg-white p-5 shadow-sm">
        <h2 className="text-xl font-semibold text-gray-900">Latest AI analysis</h2>
        {latestAnalysis ? (
          <>
            <p className="mt-1 text-sm text-gray-500">
              {latestAnalysis.analyzedAt ? 'Analyzed ' + formatDate(latestAnalysis.analyzedAt) + ' · ' : ''}
              {latestAnalysis.totalRuns} runs · {latestAnalysis.totalMiles.toFixed(1)} mi
            </p>
            <p className="mt-3 whitespace-pre-line text-gray-800">{latestAnalysis.summary}</p>
            <p className="mt-3 text-xs text-gray-400">Generated by an AI model from my run data. It can be wrong.</p>
          </>
        ) : (
          <p className="mt-2 text-gray-500">No analysis is available right now.</p>
        )}
      </section>

      <section aria-label="Weekly distance" className="mb-8 rounded-lg border border-gray-200 bg-white p-5 shadow-sm">
        <div className="flex items-baseline justify-between">
          <h2 className="text-xl font-semibold text-gray-900">Miles per week</h2>
          <span className="text-sm text-gray-500">last 12 weeks: {last12Miles.toFixed(1)} mi</span>
        </div>
        <div className="mt-4">
          <WeeklyChart weekly={weekly} />
        </div>
      </section>

      <section aria-label="Recent runs" className="mb-4 rounded-lg border border-gray-200 bg-white p-5 shadow-sm">
        <h2 className="text-xl font-semibold text-gray-900">Recent runs</h2>
        {recentRuns.length === 0 ? (
          <p className="mt-2 text-gray-500">No runs yet.</p>
        ) : (
          <table className="mt-3 w-full text-left text-sm">
            <thead>
              <tr className="border-b border-gray-200 text-gray-500">
                <th className="py-2 pr-4 font-medium">Date</th>
                <th className="py-2 pr-4 text-right font-medium">Distance (mi)</th>
                <th className="py-2 text-right font-medium">Pace (min/mi)</th>
              </tr>
            </thead>
            <tbody>
              {recentRuns.map((run, i) => (
                <tr key={run.date + '-' + i} className="border-b border-gray-100 last:border-0">
                  <td className="py-2 pr-4">{run.date}</td>
                  <td className="py-2 pr-4 text-right">{run.miles.toFixed(2)}</td>
                  <td className="py-2 text-right">{run.pace}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <p className="text-xs text-gray-400">
        Updated {new Date(data.generatedAt).toLocaleString()}; the data refreshes about once a minute.
      </p>
    </div>
  );
}
