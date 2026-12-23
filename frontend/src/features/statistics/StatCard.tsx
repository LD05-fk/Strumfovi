import { Card, Stack, Typography } from '@mui/material'

type StatCardProps = {
  label: string
  value: number
  helperText: string
}

const numberFormatter = new Intl.NumberFormat('hr-HR')

export function StatCard({ label, value, helperText }: StatCardProps) {
  return (
    <Card
      role="group"
      aria-label={label}
      sx={{ maxWidth: (theme) => theme.spacing(45), p: 2 }}
    >
      <Stack spacing={0.5}>
        <Typography
          variant="body2"
          sx={{
            color: 'text.primary',
            fontWeight: (theme) => theme.typography.h6.fontWeight,
          }}
        >
          {label}
        </Typography>
        <Typography
          component="p"
          variant="h1"
          sx={{ color: 'primary.main', m: 0 }}
        >
          {numberFormatter.format(value)}
        </Typography>
        <Typography variant="body2" sx={{ color: 'text.secondary' }}>
          {helperText}
        </Typography>
      </Stack>
    </Card>
  )
}
