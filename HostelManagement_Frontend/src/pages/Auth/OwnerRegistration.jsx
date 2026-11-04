import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import FormInput from '../../components/FormInput'
import FormSelect from '../../components/FormSelect'
import { Alert, Button } from '../../components/ui'
import AuthLayout from '../../layouts/AuthLayout'
import authService from '../../services/authService'
import subscriptionService from '../../services/subscriptionService'
import { loadRazorpay } from '../../utils/razorpayLoader'
import { availableBillingCycles, billingCycleLabel } from '../../utils/billingCycles'
import './OwnerRegistration.css'

const OwnerRegistration = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const [selectedPlan, setSelectedPlan] = useState(null)
  const [selectedVersion, setSelectedVersion] = useState(null)
  const [billingCycle, setBillingCycle] = useState('MONTHLY')
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [apiError, setApiError] = useState('')
  const [errors, setErrors] = useState({})
  const [checkout, setCheckout] = useState(null)
  const [formData, setFormData] = useState({
    displayName: '',
    username: '',
    password: '',
    confirmPassword: '',
    phoneNumber: '',
  })

  useEffect(() => {
    const loadSelectedPlan = async () => {
      const planId = new URLSearchParams(location.search).get('planId') || location.state?.selectedPlan?.planId

      if (!planId) {
        navigate('/landing#pricing', { replace: true })
        return
      }

      try {
        setLoading(true)
        setApiError('')
        const response = await subscriptionService.getSubscriptionPlans()
        const plans = (response.data?.data || response.data || []).map(normalizePlan)
        const plan = plans.find((item) => item.planId === planId)

        if (!plan) {
          navigate('/landing#pricing', { replace: true })
          return
        }

        const version = plan.currentVersionId
          ? {
              versionId: plan.currentVersionId,
              versionNumber: plan.versionNumber || 1,
              priceMonthly: plan.priceMonthly,
              priceQuarterly: plan.priceQuarterly,
              priceAnnually: plan.priceAnnually,
              availableBillingCycles: plan.availableBillingCycles,
              trialDays: plan.trialDays || 0,
            }
          : await loadCurrentVersion(plan.planId)

        if (!version?.versionId) {
          setApiError('The selected plan is not available right now. Please choose another plan.')
          return
        }

        setSelectedPlan(plan)
        setSelectedVersion(version)
        setBillingCycle(availableBillingCycles(version)[0] || 'MONTHLY')
      } catch (error) {
        setApiError(error.response?.data?.message || 'Unable to load the selected plan. Please try again.')
      } finally {
        setLoading(false)
      }
    }

    loadSelectedPlan()
  }, [location.search, location.state, navigate])

  const loadCurrentVersion = async (planId) => {
    const response = await subscriptionService.getSubscriptionPlanVersions(planId)
    const versions = response.data?.data || response.data || []
    return versions.find((version) => version.isCurrent) || versions[0]
  }

  const validateForm = () => {
    const nextErrors = {}
    if (!formData.displayName.trim()) nextErrors.displayName = 'Display name is required'
    if (!formData.username.trim()) nextErrors.username = 'Username is required'
    else if (formData.username.length < 4) nextErrors.username = 'Username must be at least 4 characters'
    if (!formData.password) nextErrors.password = 'Password is required'
    else if (!/^(?=.*[A-Z])(?=.*[a-z])(?=.*\d)(?=.*[@#$%^&+=!]).{8,20}$/.test(formData.password)) {
      nextErrors.password = 'Use 8-20 characters with uppercase, lowercase, number, and special character'
    }
    if (formData.password !== formData.confirmPassword) nextErrors.confirmPassword = 'Passwords do not match'
    if (!/^[6-9]\d{9}$/.test(formData.phoneNumber)) nextErrors.phoneNumber = 'Enter a valid 10-digit Indian mobile number'
    return nextErrors
  }

  const handleChange = (event) => {
    const { name, value } = event.target
    setFormData((current) => ({ ...current, [name]: value }))
    if (errors[name]) setErrors((current) => ({ ...current, [name]: '' }))
  }

  const handleRegister = async (event) => {
    event.preventDefault()
    const nextErrors = validateForm()
    if (Object.keys(nextErrors).length) {
      setErrors(nextErrors)
      return
    }

    if (!selectedVersion) {
      setApiError('Please choose a subscription plan before registering.')
      return
    }

    try {
      setSubmitting(true)
      setApiError('')
      const response = await subscriptionService.registerOwnerWithSubscription({
        displayName: formData.displayName.trim(),
        username: formData.username.trim(),
        password: formData.password,
        phoneNumber: formData.phoneNumber,
        versionId: selectedVersion.versionId,
        billingCycle,
      })
      const registration = response.data?.data

      if (!registration) throw new Error('Registration did not return a subscription status.')

      if (!registration.paymentRequired) {
        navigate('/login', {
          replace: true,
          state: { message: `Registration successful. Your ${selectedPlan.planName} subscription is ${registration.subscriptionStatus.toLowerCase()}. Please sign in.` },
        })
        return
      }

      // Payment endpoints require an owner token. Keep it in component state so registration does not log the user in.
      const loginResponse = await authService.login(formData.username.trim(), formData.password, 'OWNER')
      const paymentToken = loginResponse.data?.token
      if (!paymentToken) throw new Error('Unable to prepare secure checkout. Please sign in and complete payment.')

      setCheckout({ paymentToken })
    } catch (error) {
      setApiError(error.response?.data?.message || error.message || 'Registration failed. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }

  if (checkout) {
    return (
      <SubscriptionCheckout
        billingCycle={billingCycle}
        paymentToken={checkout.paymentToken}
        plan={selectedPlan}
        versionId={selectedVersion?.versionId}
      />
    )
  }

  return (
    <AuthLayout
      title="Complete Your Registration"
      subtitle="Create your hostel management account to get started"
    >
      {loading ? (
        <div className="loading-state"><p>Loading your selected plan...</p></div>
      ) : apiError && !selectedPlan ? (
        <Alert tone="error">{apiError}</Alert>
      ) : (
        <form onSubmit={handleRegister} className="registration-form">
          {apiError && <Alert tone="error">{apiError}</Alert>}

          <div className="selected-plan-info">
            <p className="plan-confirmation">
              Selected plan: <strong>{selectedPlan?.planName}</strong>
              {selectedVersion?.trialDays > 0 && <span className="trial-info">{selectedVersion.trialDays} days free trial</span>}
            </p>
            <Button type="button" label="Change plan" variant="secondary" onClick={() => navigate('/landing#pricing')} />
          </div>

          <FormInput label="Display Name" name="displayName" type="text" value={formData.displayName} onChange={handleChange} placeholder="Your Hostel Name" required error={errors.displayName} />
          <FormInput label="Username" name="username" type="text" value={formData.username} onChange={handleChange} placeholder="Choose a unique username" required error={errors.username} />
          <FormInput
            label="Phone Number"
            name="phoneNumber"
            type="tel"
            inputMode="numeric"
            value={formData.phoneNumber}
            onChange={(event) => handleChange({ target: { name: 'phoneNumber', value: event.target.value.replace(/\D/g, '').slice(0, 10) } })}
            placeholder="9876543210"
            maxLength={10}
            required
            error={errors.phoneNumber}
          />
          <FormSelect label="Billing Cycle" name="billingCycle" value={billingCycle} onChange={(event) => setBillingCycle(event.target.value)} options={availableBillingCycles(selectedVersion).map((cycle) => ({ value: cycle, label: billingCycleLabel[cycle] }))} required />
          <div className="grid gap-3 sm:grid-cols-2">
            <FormInput label="Password" name="password" type="password" value={formData.password} onChange={handleChange} placeholder="Minimum 8 characters" required error={errors.password} />
            <FormInput label="Confirm Password" name="confirmPassword" type="password" value={formData.confirmPassword} onChange={handleChange} placeholder="Repeat your password" required error={errors.confirmPassword} />
          </div>
          <div className="form-actions form-actions-single">
            <Button type="submit" label="Continue" loading={submitting} fullWidth />
          </div>
        </form>
      )}
    </AuthLayout>
  )
}

const SubscriptionCheckout = ({ billingCycle, paymentToken, plan, versionId }) => {
  const navigate = useNavigate()
  const paymentStarted = useRef(false)
  const [loading, setLoading] = useState(false)
  const [apiError, setApiError] = useState('')
  const [paymentData, setPaymentData] = useState(null)

  const handleCreateOrder = async () => {
    try {
      setLoading(true)
      setApiError('')
      await loadRazorpay()
      const response = await subscriptionService.createPaymentOrder({ versionId, billingCycle, couponCode: null }, paymentToken)
      const orderData = response.data?.data
      if (!orderData?.orderId) throw new Error('Payment provider did not create an order.')
      setPaymentData(orderData)

      const checkout = new window.Razorpay({
        key: import.meta.env.VITE_RAZORPAY_KEY_ID || orderData.providerKey,
        amount: orderData.amount,
        currency: orderData.currency || 'INR',
        order_id: orderData.orderId,
        name: 'HostelHub',
        description: `${plan?.planName} subscription`,
        handler: (payment) => handlePaymentSuccess(orderData.orderId, payment),
        prefill: { contact: '' },
        theme: { color: '#0284c7' },
      })
      checkout.on('payment.failed', async (response) => {
        const reason = response?.error?.description || 'Payment was not completed.'
        try {
          await subscriptionService.recordPaymentFailure({
            orderId: orderData.orderId,
            reason,
            paymentId: response?.error?.metadata?.payment_id || response?.error?.payment_id,
          }, paymentToken)
        } catch (failureError) {
          console.error('Unable to record subscription payment failure:', failureError)
        }
        setApiError(`${reason} You can try again.`)
      })
      checkout.open()
    } catch (error) {
      setApiError(error.response?.data?.message || error.message || 'Failed to create payment order.')
    } finally {
      setLoading(false)
    }
  }

  const handlePaymentSuccess = async (orderId, payment) => {
    try {
      setLoading(true)
      setApiError('')
      const response = await subscriptionService.verifyPayment({
        orderId,
        paymentId: payment.razorpay_payment_id,
        signature: payment.razorpay_signature,
        versionId,
        billingCycle,
      }, paymentToken)

      if (!response.data?.data?.verified) throw new Error('Payment verification failed. Please try again.')
      navigate('/login', { replace: true, state: { message: 'Payment successful. Your subscription is active. Please sign in.' } })
    } catch (error) {
      setApiError(error.response?.data?.message || error.message || 'Payment verification failed.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (paymentStarted.current) return
    paymentStarted.current = true
    handleCreateOrder()
  }, [])

  return (
    <AuthLayout title="Complete Your Payment" subtitle="Secure payment to activate your subscription">
      <div className="checkout-container">
        {apiError && <Alert tone="error">{apiError}</Alert>}
        <div className="order-summary">
          <h3>Order Summary</h3>
          <div className="summary-item"><span>Plan:</span><strong>{plan?.planName}</strong></div>
          <div className="summary-item"><span>Billing Cycle:</span><strong>{billingCycle}</strong></div>
          {paymentData && <div className="summary-item total"><span>Total Amount:</span><strong>₹{paymentData.amount / 100}</strong></div>}
        </div>
        <Button type="button" label="Proceed to Payment" onClick={handleCreateOrder} loading={loading} disabled={loading} fullWidth size="lg" />
        <p className="payment-info">You will be redirected to Razorpay to complete the payment securely.</p>
      </div>
    </AuthLayout>
  )
}

export default OwnerRegistration

const normalizePlan = (plan) => ({
  ...plan,
  planId: plan.planId || plan.id,
  planName: plan.planName || plan.name,
  priceAnnually: plan.priceAnnually ?? plan.priceAnnual,
  priceQuarterly: plan.priceQuarterly,
})
