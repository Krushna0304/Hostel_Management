import { PageHeader, EmptyState } from '../../components/ui'

const AdminHostels = () => {
  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Monitoring"
        title="Hostels"
        description="Monitor all hostels across the platform"
      />

      <EmptyState
        title="Coming Soon"
        description="Hostel monitoring module is being developed. Check back soon for full functionality."
      />
    </div>
  )
}

export default AdminHostels
