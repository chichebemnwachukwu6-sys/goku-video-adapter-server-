# GOKU Studio (Android)

Android Jetpack Compose client and adapter console rewritten from `chichebemnwachukwu6-sys/goku-video-adapter-server-` ("GOKU AI Movie Studio Video Generation backend").

## Features

- **Scene Director (`Compose`)**: Compose video generation requests (`prompt`, `negative_prompt`, model profile, aspect ratio, duration, FPS, resolution, and optional seed) with a live serialized JSON payload preview and copy-to-clipboard support.
- **Render Queue (`Queue`)**: Track dispatched jobs, inspect HTTP status codes and raw adapter responses, poll remote job statuses (`GET /v1/videos/generations/{id}`), and copy output video URLs.
- **Adapter Server & Diagnostics (`Server`)**: Configure and persist your GOKU adapter server base URL, optional Bearer token, and custom endpoint paths via Jetpack DataStore, and run live HTTP health checks (`GET /health`) with latency reporting.

## Notes

- The imported GitHub repository contained only `README.md` with no backend source files, endpoints, or models. Configure a running GOKU Video Adapter Server URL in the **Server** tab to dispatch live requests.
