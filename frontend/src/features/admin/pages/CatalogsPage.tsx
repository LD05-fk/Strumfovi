import { Box, Tab, Tabs, Typography } from '@mui/material'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { hr } from '../../../i18n/hr'
import { useAdminCatalog } from '../catalogQueries'
import type { CatalogKind } from '../catalogTypes'
import { CatalogEditor } from '../components/CatalogEditor'

const catalogKinds: CatalogKind[] = ['art-fields', 'opportunity-types']

function readTab(value: string | null): CatalogKind {
  return value === 'opportunity-types' ? 'opportunity-types' : 'art-fields'
}

export function CatalogsPage() {
  usePageTitle(hr.admin.catalogs.pageTitle)
  const [searchParams, setSearchParams] = useSearchParams()
  const tabParam = searchParams.get('tab')
  const activeTab = readTab(tabParam)
  const [page, setPage] = useState(1)
  const catalog = useAdminCatalog(activeTab, page)

  useEffect(() => {
    if (tabParam === 'art-fields' || tabParam === 'opportunity-types') return
    const nextParams = new URLSearchParams(searchParams)
    nextParams.set('tab', 'art-fields')
    setSearchParams(nextParams, { replace: true })
  }, [searchParams, setSearchParams, tabParam])

  function changeTab(kind: CatalogKind) {
    setPage(1)
    setSearchParams({ tab: kind })
  }

  return (
    <Box>
      <Typography component="h1" variant="h1" sx={{ mb: 3 }}>
        {hr.admin.catalogs.pageTitle}
      </Typography>
      <Tabs
        value={activeTab}
        onChange={(_event, value: CatalogKind) => changeTab(value)}
        aria-label={hr.admin.catalogs.pageTitle}
        variant="scrollable"
        scrollButtons="auto"
        sx={{ mb: 3, borderBottom: 1, borderColor: 'divider' }}
      >
        <Tab
          value={catalogKinds[0]}
          label={hr.admin.catalogs.artFields}
          aria-label={hr.admin.catalogs.artFieldsTab}
          id="catalog-tab-art-fields"
          aria-controls="catalog-panel"
        />
        <Tab
          value={catalogKinds[1]}
          label={hr.admin.catalogs.opportunityTypes}
          aria-label={hr.admin.catalogs.opportunityTypesTab}
          id="catalog-tab-opportunity-types"
          aria-controls="catalog-panel"
        />
      </Tabs>
      <Box
        role="tabpanel"
        id="catalog-panel"
        aria-labelledby={
          activeTab === 'art-fields'
            ? 'catalog-tab-art-fields'
            : 'catalog-tab-opportunity-types'
        }
      >
        <CatalogEditor
          key={activeTab}
          kind={activeTab}
          items={catalog.data?.data ?? []}
          total={catalog.data?.meta.total ?? 0}
          page={page}
          isPending={catalog.isPending}
          error={catalog.error}
          onRetry={() => void catalog.refetch()}
          onPageChange={setPage}
        />
      </Box>
    </Box>
  )
}
