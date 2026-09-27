import { PageHeader, EmptyState } from '../../components/ui'

const AdminPayments = () => {
  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Monitoring"
        title="Payments"
        description="Monitor payments and reconcile transactions"
      />

      <EmptyState
        title="Coming Soon"
        description="Payment monitoring module is being developed. Check back soon for full functionality."
      />
    </div>
  )
}

export default AdminPayments
