# Sessions

## Introduction

The Sessions plugin adds an admin-only management page in Jenkins to monitor active sessions across:
- User sessions
- HTTP sessions
- API token usage by active users
- Running and queued builds
- Agent online/offline status

It also provides actions to invalidate a user's active HTTP sessions and interrupt/cancel active build activity from the same page.

## Getting started

After installing the plugin, open **Manage Jenkins** and click **Sessions**.

This plugin has no global configuration screen, no Pipeline step, and no Configuration as Code entries.

Main page sections:
- `/manage/sessions/user`
- `/manage/sessions/http`
- `/manage/sessions/api`
- `/manage/sessions/build`
- `/manage/sessions/agent`

## Issues

Report issues and enhancements in [GitHub Issues](https://github.com/jenkinsci/sessions-plugin/issues).

## Contributing

Refer to our [contribution guidelines](https://github.com/jenkinsci/.github/blob/master/CONTRIBUTING.md)

## LICENSE

Licensed under MIT, see [LICENSE](LICENSE.md)
