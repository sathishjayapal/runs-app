import React from 'react';
import LoginForm from 'app/login/login-form';

export default function Login() {
  return (
    <div className="flex items-center justify-center min-h-screen bg-gray-100">
      <div className="bg-white p-8 rounded-lg shadow-md max-w-md w-full">
        <h2 className="text-2xl font-semibold mb-6 text-center">Sign In</h2>
        <LoginForm />
      </div>
    </div>
  );
}
