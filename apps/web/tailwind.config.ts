import type { Config } from 'tailwindcss';

export default {
  content: ['./src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        brand: {
          50: '#fff7ed',
          100: '#ffedd5',
          200: '#fed7aa',
          300: '#fdba74',
          400: '#fb923c',
          500: '#f97316',
          600: '#c54b0c',
          700: '#a93c0a',
          800: '#8b310d',
          900: '#722b10',
        },
        gold: {
          50: '#fffbed',
          100: '#fff3c4',
          200: '#ffe58a',
          300: '#f5d357',
          400: '#e8ba2b',
          500: '#d4a017',
          600: '#a7770e',
          700: '#845a10',
          800: '#6c4814',
          900: '#593c15',
        },
        green: {
          50: '#f2f8f3',
          100: '#e0efe2',
          200: '#bddcc3',
          300: '#8fc49b',
          400: '#5ca56e',
          500: '#38854d',
          600: '#267143',
          700: '#1e5c37',
          800: '#194b30',
          900: '#153d27',
          950: '#0a2215',
        },
      },
      fontFamily: {
        sans: ['system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'sans-serif'],
      },
    },
  },
  plugins: [],
} satisfies Config;
