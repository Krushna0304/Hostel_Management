# Hostel Management Frontend

React 18 single page application built with Vite, Tailwind CSS, and React Router.

## Requirements

- Node.js 18 or newer
- npm 9 or newer
- A running backend API (default: `http://localhost:8080`)

## Getting started

```bash
npm ci
```

Copy `.env.example` to `.env.local` and set `VITE_API_URL` if your API is not at the default address. Start the development server with:

```bash
npm run dev
```

Vite serves the application at `http://localhost:3000`. The development server proxies `/api` requests to the backend configured in `vite.config.js`.

## Available scripts

- `npm run dev` — start the local development server
- `npm run build` — create a production build in `dist/`
- `npm run preview` — serve the production build locally
- `npm run lint` — run ESLint

## Project layout

```text
.
├── docs/       # Feature, component, and development documentation
├── public/     # Static assets and standalone landing page
├── src/
│   ├── components/
│   ├── constants/
│   ├── contexts/
│   ├── hooks/
│   ├── layouts/
│   ├── pages/
│   ├── services/
│   ├── styles/
│   ├── types/
│   └── utils/
├── index.html
├── package.json
└── vite.config.js
```

`src/App.jsx` defines application routing. API calls are grouped in `src/services/`, with shared request configuration in `apiClient.js`.

## Documentation

- [Feature and settlement guides](docs/settlements/)
- [Component notes](docs/components/)
- [Development and troubleshooting](docs/development/)
