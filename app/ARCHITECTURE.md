# App architecture

The app is being moved to Clean Architecture one feature at a time. Presentation classes are
grouped under `ui/<feature>/`; `MainActivity` remains the navigation host, and shared presentation
helpers live in `ui/common/`.

Current UI feature packages:

- `ui/auth/` — sign-in and registration.
- `ui/classes/` — class list, class workspace, and class creation.
- `ui/assignments/` — assignment creation/details and submissions.
- `ui/attendance/` — teacher marking, student history, and attendance chart.
- `ui/marks/` — teacher result entry and publication.
- `ui/announcements/` — announcement creation and student details.
- `ui/dashboard/` and `ui/profile/` — main navigation sections.
- `ui/components/` — reusable visual components; `ui/common/` — shared UI and image helpers.

The current app has no timetable feature, so there is no empty timetable package. Add
`ui/timetable/` together with its domain and data layers when timetable screens are implemented.

## Layers

- `ui/<feature>/` is the presentation layer for each feature: screens, input validation, and
  feature navigation.
- `domain/` contains feature models, repository interfaces, and use cases. It does not depend on
  Firebase or Android UI classes.
- `data/` contains implementations of domain repositories and Firebase-specific operations.
- `ui/components/` contains visual components reused by multiple screens, such as `SchoolCard`.
- `AppContainer` is the composition root. It connects data implementations to domain use cases.

## Authentication example

`AuthActivity` handles the login, registration, teacher-code, and password-reset screens. It calls
`AuthUseCases`; those use cases depend on `AuthRepository`; `FirebaseAuthRepository` implements
that interface and owns Firebase Auth/Firestore calls.

For a new feature, keep screen state and navigation in `ui/<feature>/`, define the feature
contract and use cases in `domain/<feature>/`, then add its Firebase implementation in
`data/<feature>/`. Migrate existing features in small steps and build after each step; features
not yet migrated may still access Firebase from their current UI classes.
