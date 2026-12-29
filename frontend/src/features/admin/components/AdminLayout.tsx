import {
  Box,
  Button,
  Stack,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { Link as RouterLink, Outlet, useLocation } from 'react-router'
import { ADMIN_NAV_ITEMS } from '../adminNavigation'

export function AdminLayout() {
  const location = useLocation()
  const theme = useTheme()
  const desktop = useMediaQuery(theme.breakpoints.up('md'))

  return (
    <Stack
      direction={desktop ? 'row' : 'column'}
      spacing={{ xs: 2, md: 3 }}
      sx={{ alignItems: 'flex-start' }}
    >
      {desktop ? (
        <Box
          component="nav"
          aria-label="Administracija"
          sx={{ width: 220, flexShrink: 0 }}
        >
          <Stack
            component="ul"
            spacing={0.5}
            sx={{ listStyle: 'none', m: 0, p: 0 }}
          >
            {ADMIN_NAV_ITEMS.map((item) => {
              const selected = location.pathname === item.to
              const Icon = item.icon
              return (
                <Box component="li" key={item.to}>
                  <Button
                    component={RouterLink}
                    to={item.to}
                    aria-current={selected ? 'page' : undefined}
                    startIcon={<Icon />}
                    sx={{
                      justifyContent: 'flex-start',
                      width: '100%',
                      color: selected ? 'primary.main' : 'text.primary',
                      bgcolor: selected ? 'primary.light' : 'transparent',
                      '&:hover': { bgcolor: 'primary.light' },
                    }}
                  >
                    {item.label}
                  </Button>
                </Box>
              )
            })}
          </Stack>
        </Box>
      ) : (
        <Box
          component="nav"
          aria-label="Administracija"
          sx={{
            width: '100%',
            overflowX: 'auto',
            bgcolor: 'background.paper',
            borderRadius: 1,
            p: 0.5,
          }}
        >
          <Stack component="ul" direction="row" spacing={0.5} sx={{ listStyle: 'none', m: 0, p: 0 }}>
            {ADMIN_NAV_ITEMS.map((item) => {
              const selected = location.pathname === item.to
              return (
                <Box component="li" key={item.to}>
                  <Button
                    component={RouterLink}
                    to={item.to}
                    aria-current={selected ? 'page' : undefined}
                    sx={{
                      flexShrink: 0,
                      color: selected ? 'primary.main' : 'text.primary',
                      bgcolor: selected ? 'primary.light' : 'transparent',
                    }}
                  >
                    {item.label}
                  </Button>
                </Box>
              )
            })}
          </Stack>
        </Box>
      )}

      <Box sx={{ minWidth: 0, width: '100%' }}>
        <Outlet />
      </Box>
    </Stack>
  )
}
