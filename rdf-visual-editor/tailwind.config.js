/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{vue,ts}'],
  theme: {
    extend: {
      colors: {
        shape: {
          header: '#1e40af',
          border: '#3b82f6',
          bg: '#eff6ff',
        },
        enumeration: {
          header: '#065f46',
          border: '#10b981',
          bg: '#ecfdf5',
        },
      },
    },
  },
  plugins: [],
}
