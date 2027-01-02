import PeopleAltOutlinedIcon from '@mui/icons-material/PeopleAltOutlined'
import SettingsOutlinedIcon from '@mui/icons-material/SettingsOutlined'
import TuneOutlinedIcon from '@mui/icons-material/TuneOutlined'
import { hr } from '../../i18n/hr'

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
  {
    label: hr.admin.catalogs.navLabel,
    to: '/admin/catalogs',
    icon: TuneOutlinedIcon,
  },
  {
    label: hr.admin.settings.navLabel,
    to: '/admin/settings',
    icon: SettingsOutlinedIcon,
  },
]
