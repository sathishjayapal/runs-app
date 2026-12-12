import React from 'react';
import useDocumentTitle from 'app/common/use-document-title';
import {useAuth} from 'app/common/use-auth';
import DashboardView, {useDashboardData} from 'app/dashboard/dashboard-view';
import LoginForm from 'app/login/login-form';

/**
 * One home page for everyone: the public, read-only dashboard. Visitors who are not logged in get a
 * sign-in widget beside it; logged-in users get the dashboard full width (the menu has the editable pages).
 */
export default function Home() {
  const {currentUser, loading} = useAuth();
  const {state, data} = useDashboardData();
  useDocumentTitle();

  if (loading) {
    return <div className="text-gray-500">Loading…</div>;
  }

  if (currentUser) {
    return (
      <>
        <DashboardView state={state} data={data}/>
        <p className="mt-2 text-sm text-gray-500">
          API documentation: <a href={process.env.API_PATH + '/swagger-ui.html'} target="_blank" className="underline">Swagger UI</a>
        </p>
      </>
    );
  }

  return (
    <div className="lg:grid lg:grid-cols-3 lg:gap-8">
      <div className="lg:col-span-2">
        <DashboardView state={state} data={data}/>
      </div>
      <aside className="mt-8 lg:mt-0" aria-label="Sign in">
        <div className="rounded-lg border border-gray-200 bg-white p-6 shadow-sm lg:sticky lg:top-6">
          <h2 className="mb-1 text-xl font-semibold text-gray-900">Sign in</h2>
          <p className="mb-4 text-sm text-gray-500">
            Sign in to import runs, keep a journal and manage the data. The dashboard on the left is public and read-only.
          </p>
          <LoginForm autoFocus={false}/>
        </div>
      </aside>
    </div>
  );
}
