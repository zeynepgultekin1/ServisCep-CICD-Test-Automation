# ServisCep frontend

React + TypeScript frontend. The backend remains a separate Spring Boot application.

## Requirements

- Node.js 20.19+ or 22.12+
- Spring Boot backend running at `http://localhost:8080`

## Run locally

From the `frontend` directory:

```powershell
npm install
npm run dev
```

Open the Vite URL printed in the terminal (normally `http://localhost:5173`). Requests to `/api` are proxied to `http://localhost:8080`. Change the target in
`vite.config.ts` if the backend uses another local address.

## Production build

```powershell
npm run build
```

Build output is written to `dist/`.
