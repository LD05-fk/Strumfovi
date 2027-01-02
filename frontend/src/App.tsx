import { Stack, Typography } from '@mui/material'
import { lazy, Suspense } from 'react'
import {
    createBrowserRouter,
    createRoutesFromElements,
    Navigate,
    Route,
    RouterProvider,
} from 'react-router'
import { AppLayout } from './components/layout/AppLayout'
import { usePageTitle } from './components/layout/usePageTitle'
import { ErrorState } from './components/state/ErrorState'
import { ForbiddenPage } from './components/state/ForbiddenPage'
import { LoadingState } from './components/state/LoadingState'
import { NotFoundPage } from './components/state/NotFoundPage'
import { NotifyProvider } from './components/state/NotifyProvider'
import { ChooseRolePage } from './features/auth/pages/ChooseRolePage'
import { AuthErrorHandler } from './features/auth/routing/AuthErrorHandler'
import { OnboardingOnly } from './features/auth/routing/OnboardingOnly'
import { RequireAuth } from './features/auth/routing/RequireAuth'
import { RequireRole } from './features/auth/routing/RequireRole'
import { useCurrentUser } from './features/auth/useCurrentUser'
import { ArtistProfilePage } from './features/artist-profile/ArtistProfilePage'
import { HomePage } from './features/auth/pages/HomePage'
import { OpportunitySearchPage } from './features/opportunities/pages/OpportunitySearchPage'
import { hr } from './i18n/hr'
import { OrganizerProfilePage } from './features/organizer-profile/OrganizerProfilePage'
import { PublicPortfolioPage } from './features/public-portfolio/PublicPortfolioPage'
import { OpportunityEditorPage } from './features/opportunities/pages/OpportunityEditorPage'
import { MyPortfolioPage } from './features/portfolio/MyPortfolioPage'
import { ArtworkFormPage } from './features/portfolio/ArtworkFormPage'
import { OpportunityDetailPage } from './features/opportunities/pages/OpportunityDetailPage'
import { MyOpportunitiesPage } from './features/opportunities/pages/MyOpportunitiesPage'
import { MyApplicationsPage } from './features/applications/pages/MyApplicationsPage'
import { ApplicationApplyPage } from './features/applications/pages/ApplicationApplyPage'
import { ApplicationDetailPage } from './features/applications/pages/ApplicationDetailPage'
import { OrganizerStatisticsPage } from './features/statistics/OrganizerStatisticsPage'
import { OpportunityApplicationsPage } from './features/applications/pages/OpportunityApplicationsPage'
import { AdminLayout } from './features/admin/components/AdminLayout'

const UsersPage = lazy(() =>
    import('./features/admin/pages/UsersPage').then((module) => ({
        default: module.UsersPage,
    })),
)

const CatalogsPage = lazy(() =>
    import('./features/admin/pages/CatalogsPage').then((module) => ({
        default: module.CatalogsPage,
    })),
)

const SettingsPage = lazy(() =>
    import('./features/admin/pages/SettingsPage').then((module) => ({
        default: module.SettingsPage,
    })),
)

type PageProps = {
    title: string
}

function Page({ title }: PageProps) {
    usePageTitle(title)

    return (
        <Typography component="h1" variant="h1">
            {title}
        </Typography>
    )
}

function ErrorPage() {
    usePageTitle(hr.errors.errorTitle)

    return (
        <Stack
            spacing={2}
            sx={{ alignItems: 'center', textAlign: 'center', pt: 4 }}
        >
            <Typography component="h1" variant="h1">
                {hr.errors.errorTitle}
            </Typography>
            <ErrorState onRetry={() => window.location.reload()} />
        </Stack>
    )
}

function ProfileRoute() {
    const { data: user } = useCurrentUser()

    return user?.role === 'ARTIST' ? (
        <ArtistProfilePage />
    ) : (
        <OrganizerProfilePage />
    )
}

function AppRouteLayout() {
    return (
        <>
            <AuthErrorHandler />
            <AppLayout />
        </>
    )
}

const router = createBrowserRouter(
    createRoutesFromElements(
        <Route element={<AppRouteLayout />}>
            <Route index element={<HomePage />} />
            <Route path="opportunities" element={<OpportunitySearchPage />} />
            <Route
                path="my-opportunities"
                element={
                    <RequireRole roles={['ORGANIZER']}>
                        <MyOpportunitiesPage />
                    </RequireRole>
                }
            />
            <Route
                path="organizer/statistics"
                element={
                    <RequireRole roles={['ORGANIZER']}>
                        <OrganizerStatisticsPage />
                    </RequireRole>
                }
            />
            <Route
                path="organizer/opportunities/:opportunityId/applications"
                element={
                  <RequireRole roles={['ORGANIZER']}>
                    <OpportunityApplicationsPage />
                  </RequireRole>
                }
            />
            <Route
                path="opportunities/:opportunityId"
                element={<OpportunityDetailPage />}
            />
            <Route
                path="opportunities/:opportunityId/apply"
                element={
                    <RequireRole roles={['ARTIST']}>
                        <ApplicationApplyPage />
                    </RequireRole>
                }
            />
            <Route
                path="artists/:artistId"
                element={<PublicPortfolioPage />}
            />
            <Route
                path="onboarding"
                element={
                    <OnboardingOnly>
                        <ChooseRolePage />
                    </OnboardingOnly>
                }
            />
            <Route
                path="profile"
                element={
                    <RequireRole
                        roles={['ARTIST', 'ORGANIZER']}
                        unauthenticatedRedirect="/"
                    >
                        <ProfileRoute />
                    </RequireRole>
                }
            />
            <Route
                path="portfolio"
                element={
                    <RequireRole roles={['ARTIST']}>
                        <MyPortfolioPage />
                    </RequireRole>
                }
            />
            <Route
                path="portfolio/artworks/new"
                element={
                    <RequireRole roles={['ARTIST']}>
                        <ArtworkFormPage />
                    </RequireRole>
                }
            />
            <Route
                path="portfolio/artworks/:artworkId"
                element={
                    <RequireRole roles={['ARTIST']}>
                        <ArtworkFormPage />
                    </RequireRole>
                }
            />
            <Route
                path="applications/:applicationId"
                element={
                    <RequireAuth>
                        <ApplicationDetailPage />
                    </RequireAuth>
                }
            />
            <Route
                path="applications"
                element={
                    <RequireRole roles={['ARTIST']}>
                        <MyApplicationsPage />
                    </RequireRole>
                }
            />
            <Route
                path="organizer/*"
                element={
                    <RequireRole roles={['ORGANIZER']}>
                        <Page title="Organizatorski portal" />
                    </RequireRole>
                }
            />
            <Route
                path="organizer/opportunities/new"
                element={
                    <RequireRole roles={['ORGANIZER']}>
                        <OpportunityEditorPage mode="create" />
                    </RequireRole>
                }
            />
            <Route
                path="organizer/opportunities/:opportunityId/edit"
                element={
                    <RequireRole roles={['ORGANIZER']}>
                        <OpportunityEditorPage mode="edit" />
                    </RequireRole>
                }
            />
            <Route
                path="admin"
                element={
                    <RequireRole roles={['ADMIN']}>
                        <Navigate to="/admin/users" replace />
                    </RequireRole>
                }
            />
            <Route
                path="admin/*"
                element={
                    <RequireRole roles={['ADMIN']}>
                        <AdminLayout />
                    </RequireRole>
                }
            >
                <Route index element={<Navigate to="users" replace />} />
                <Route
                    path="users"
                    element={
                        <Suspense fallback={<LoadingState lines={3} />}>
                            <UsersPage />
                        </Suspense>
                    }
                />
                <Route
                    path="catalogs"
                    element={
                        <Suspense fallback={<LoadingState lines={3} />}>
                            <CatalogsPage />
                        </Suspense>
                    }
                />
                <Route
                    path="settings"
                    element={
                        <Suspense fallback={<LoadingState lines={3} />}>
                            <SettingsPage />
                        </Suspense>
                    }
                />
                <Route path="*" element={<NotFoundPage />} />
            </Route>
            <Route path="403" element={<ForbiddenPage />} />
            <Route path="error" element={<ErrorPage />} />
            <Route path="*" element={<NotFoundPage />} />
        </Route>,
    ),
)

function App() {
    return (
        <NotifyProvider>
            <RouterProvider router={router} />
        </NotifyProvider>
    )
}

export default App
