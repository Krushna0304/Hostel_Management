import { PageHeader, EmptyState } from '../../components/ui'

const AdminTenants = () => {
  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Management"
        title="Tenants"
        description="Manage tenant accounts and monitor activities"
      />

      <EmptyState
        title="Coming Soon"
        description="Tenant management module is being developed. Check back soon for full functionality."
      />
    </div>
  )
}

export default AdminTenants
