# TenantFlow

A small-business invoicing workspace demo with an indigo operations desk template with cool neutrals and restrained persimmon accents. The dashboard includes workspace switching, invoice and customer workflows, team roles, subscription states, activity notifications, CSV exports, and responsive layouts.

**Live preview:** [Open TenantFlow](https://jay123-source.github.io/jayy.github.io/tenantflow/)

## Run locally

Open `index.html` or serve this folder with any static web server. No build step is required. Demo records stay in this browser's local storage.

## Demo interactions

- Create invoices, update invoice statuses, filter and search, and export invoice CSV.
- Add, edit, inspect, remove, and export customers.
- Add teammates, update workspace roles, remove members, and see seat limits.
- Switch between sample workspaces, save business name, email and currency, and reset sample data.
- Change sample plans, browse activity, and adjust the illustrative revenue chart range.

## Demo limitations

The GitHub Pages site is a browser-only preview. Authentication, invitations, billing, payment state, revenue history, and reminders are simulated; records are stored in local storage. The preview does not include server-backed identity, real tenant isolation, shared durable data, payment collection, email delivery, or scheduled workers.

## Full-stack source

Download [`deployed-src.zip`](deployed-src.zip) and unzip it to inspect the AppDeploy implementation. It contains organization membership checks, tenant-scoped records, subscription limits, team actions, scheduled reminder logic, and deployment configuration. The source is public, but the backend is not deployed: the connected AppDeploy account's free deployment window expired, and server deployment requires an active plan.

For production, connect an authenticated API and PostgreSQL, verified billing webhooks, and a durable queue or transactional outbox for retry-safe jobs. Keep provider secrets in deployment environment variables and test tenant isolation and role checks before handling real business data.

## Built with

Semantic HTML, responsive CSS, and vanilla JavaScript. The static interface has no third-party JavaScript runtime.