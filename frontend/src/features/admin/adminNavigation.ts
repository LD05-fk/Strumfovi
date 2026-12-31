import PeopleAltOutlinedIcon from '@mui/icons-material/PeopleAltOutlined'

export type AdminNavItem = {
  label: string
  to: string
  icon: typeof PeopleAltOutlinedIcon
}

export const ADMIN_NAV_ITEMS: AdminNavItem[] = [
  {
    label: 'Korisnici',
    to: '/admin/users',
    icon: PeopleAltOutlinedIcon,
  },
]
