import { useState, useEffect } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'
import FormInput from '../../components/FormInput'
import FormSelect from '../../components/FormSelect'
import { Alert, Button } from '../../components/ui'
import AuthLayout from '../../layouts/AuthLayout'
import subscriptionService from '../../services/subscriptionService'
import './OwnerRegistration.css'

const OwnerRegistration = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const [step, setStep] = useState(1) // 1: Plans, 2: Registration, 3: Payment
  const [plans, setPlans] = useState([])
  const [versions, setVersions] = useState([])
  const [selectedPlan, setSelectedPlan] = useState(null)
  const [selectedVersion, setSelectedVersion] = useState(null)
  const [billingCycle, setBillingCycle] = useState('MONTHLY')
  const [loading, setLoading] = useState(false)
  const [plansLoading, setPlansLoading] = useState(true)
  const [apiError, setApiError] = useState('')

  const [formData, setFormData] = useState({
    displayName: '',
    username: '',
    password: '',
    confirmPassword: '',
    phoneNumber: '',
  })
  const [errors, setErrors] = useState({})

  const billingCycleOptions = [
    { value: 'MONTHLY', label: 'Monthly' },
    { value: 'ANNUAL', label: 'Annual' },
  ]

  // Fetch subscription plans on mount
  useEffect(() => {
    const fetchPlans = async () => {
      try {
        setPlansLoading(true)
        console.log('Fetching subscription plans...')
        const response = await subscriptionService.getSubscriptionPlans()
        console.log('Plans API response:', response)
        console.log('Response data:', response.data)
        
        if (response.data) {
          // Handle both possible response structures
          const plansData = response.data.data || response.data
          console.log('Plans data:', plansData)
          console.log('Plans count:', plansData?.length)
          
          if (Array.isArray(plansData) && plansData.length > 0) {
            setPlans(plansData)
            console.log('Plans set successfully:', plansData)
            
            // Check if there's a plan passed via state or URL query param
            const state = location.state?.selectedPlan
            const queryParams = new URLSearchParams(location.search)
            const planSlug = queryParams.get('plan')
            
            console.log('Checking for pre-selected plan...')
            console.log('State selectedPlan:', state)
            console.log('Query param plan:', planSlug)
            
            // Auto-select plan if passed
            if (state) {
              console.log('Looking for plan with ID:', state.planId)
              const plan = plansData.find(p => p.planId === state.planId)
              if (plan) {
                console.log('Found plan from state:', plan)
                setSelectedPlan(plan)
              } else {
                console.log('Plan not found in plans data')
              }
            } else if (planSlug) {
              console.log('Looking for plan with slug/name:', planSlug)
              const plan = plansData.find(p => 
                p.slug === planSlug || 
                p.planName?.toLowerCase() === planSlug.toLowerCase() ||
                p.name?.toLowerCase() === planSlug.toLowerCase()
              )
              if (plan) {
                console.log('Found plan from query:', plan)
                setSelectedPlan(plan)
              } else {
                console.log('Plan not found by slug/name')
              }
            }
          } else {
            console.log('Plans data is not an array or is empty')
            setApiError('No subscription plans available at the moment.')
          }
        } else {
          console.log('No response data')
          setApiError('Failed to load subscription plans.')
        }
      } catch (error) {
        console.error('Failed to fetch plans:', error)
        console.error('Error details:', error.response)
        setApiError('Failed to load subscription plans. Please try again.')
      } finally {
        setPlansLoading(false)
      }
    }

    fetchPlans()
  }, [location])

  // Fetch versions when plan is selected
  useEffect(() => {
    if (selectedPlan) {
      const fetchVersions = async () => {
        try {
          console.log('Fetching versions for plan:', selectedPlan.planId)
          
          // If plan has currentVersionId, use that directly instead of fetching all versions
          if (selectedPlan.currentVersionId) {
            console.log('Using current version from plan:', selectedPlan.currentVersionId)
            // Create a version object from plan data
            const currentVersion = {
              versionId: selectedPlan.currentVersionId,
              versionNumber: selectedPlan.versionNumber || 1,
              priceMonthly: selectedPlan.priceMonthly,
              priceAnnually: selectedPlan.priceAnnually,
              trialDays: selectedPlan.trialDays || 0,
              isCurrent: true
            }
            setVersions([currentVersion])
            setSelectedVersion(currentVersion)
            console.log('Current version set:', currentVersion)
          } else {
            // Fallback: fetch all versions from API
            console.log('Fetching versions from API...')
            const response = await subscriptionService.getSubscriptionPlanVersions(selectedPlan.planId)
            console.log('Versions API response:', response)
            
            if (response.data && response.data.data) {
              const versionsData = response.data.data
              setVersions(versionsData)
              
              // Auto-select current version or first version
              const currentVersion = versionsData.find(v => v.isCurrent) || versionsData[0]
              if (currentVersion) {
                setSelectedVersion(currentVersion)
                console.log('Version selected:', currentVersion)
              }
            }
          }
        } catch (error) {
          console.error('Failed to fetch versions:', error)
          console.error('Error response:', error.response)
          setApiError('Failed to load plan versions.')
        }
      }
      fetchVersions()
    }
  }, [selectedPlan])

  const validateForm = () => {
    const newErrors = {}
    if (!formData.displayName.trim()) newErrors.displayName = 'Display name is required'
    if (!formData.username.trim()) newErrors.username = 'Username is required'
    else if (formData.username.length < 3) newErrors.username = 'Username must be at least 3 characters'
    if (!formData.password.trim()) newErrors.password = 'Password is required'
    else if (formData.password.length < 8) newErrors.password = 'Password must be at least 8 characters'
    if (formData.password !== formData.confirmPassword) newErrors.confirmPassword = 'Passwords do not match'
    if (!formData.phoneNumber.trim()) newErrors.phoneNumber = 'Phone number is required'
    else if (formData.phoneNumber.length !== 10) newErrors.phoneNumber = 'Phone number must be 10 digits'
    return newErrors
  }

  const handleChange = (event) => {
    const { name, value } = event.target
    setFormData((prev) => ({ ...prev, [name]: value }))
    if (errors[name]) {
      setErrors((prev) => ({ ...prev, [name]: '' }))
    }
  }

  const handlePlanSelect = (plan) => {
    setSelectedPlan(plan)
    setApiError('')
  }

  const handleVersionSelect = (version) => {
    setSelectedVersion(version)
  }

  const handleContinuePlan = () => {
    if (!selectedVersion) {
      setApiError('Please select a plan version')
      return
    }
    setStep(2)
    setApiError('')
  }

  const handleRegister = async (e) => {
    e.preventDefault()
    const newErrors = validateForm()

    if (Object.keys(newErrors).length > 0) {
      setErrors(newErrors)
      return
    }

    if (!selectedVersion) {
      setApiError('Please select a plan')
      return
    }

    setLoading(true)
    setApiError('')

    try {
      const response = await subscriptionService.registerOwnerWithSubscription({
        displayName: formData.displayName,
        username: formData.username,
        password: formData.password,
        phoneNumber: formData.phoneNumber,
        versionId: selectedVersion.versionId,
        billingCycle: billingCycle,
      })

      if (response.data && response.data.data) {
        const registrationData = response.data.data
        
        // Check if payment is required
        if (registrationData.paymentRequired) {
          // Store data and move to payment step
          sessionStorage.setItem('subscriptionData', JSON.stringify({
            userId: registrationData.userId,
            username: registrationData.username,
            versionId: selectedVersion.versionId,
            billingCycle: billingCycle,
          }))
          setStep(3)
        } else {
          // Free plan, redirect to login
          navigate('/login', {
            state: { message: 'Registration successful! Your subscription is active. Please sign in.' }
          })
        }
      }
    } catch (error) {
      const errorData = error.response?.data
      if (errorData && typeof errorData === 'object' && !errorData.message) {
        const fieldErrors = {}
        Object.keys(errorData).forEach((field) => {
          fieldErrors[field] = errorData[field]
        })
        setErrors((prev) => ({ ...prev, ...fieldErrors }))
      } else {
        setApiError(errorData?.message || 'Registration failed. Please try again.')
      }
    } finally {
      setLoading(false)
    }
  }

  const handleBackToPlans = () => {
    setStep(1)
    setErrors({})
    setApiError('')
  }

  // Step 1: Plan Selection
  if (step === 1) {
    return (
      <AuthLayout
        title="Choose Your Hosting Plan"
        subtitle="Select the perfect subscription plan for your hostel. You can upgrade or downgrade anytime."
      >
        <div className="subscription-plans-container">
          {plansLoading ? (
            <div className="loading-state">
              <p>Loading available plans...</p>
            </div>
          ) : plans.length === 0 ? (
            <Alert tone="error">No subscription plans available at the moment.</Alert>
          ) : (
            <>
              {apiError && <Alert tone="error">{apiError}</Alert>}
              
              <div className="plans-grid">
                {plans.map((plan) => (
                  <div
                    key={plan.planId}
                    className={`plan-card ${selectedPlan?.planId === plan.planId ? 'selected' : ''}`}
                    onClick={() => handlePlanSelect(plan)}
                    role="button"
                    tabIndex={0}
                  >
                    <div className="plan-header">
                      <h3>{plan.planName}</h3>
                      {plan.isFeatured && <span className="badge">Popular</span>}
                    </div>
                    <div className="plan-price">
                      <span className="currency">₹</span>
                      <span className="amount">{plan.priceMonthly || 'Free'}</span>
                      <span className="period">/month</span>
                    </div>
                    <p className="plan-description">{plan.description}</p>
                    <ul className="plan-features">
                      {plan.features && (
                        Array.isArray(plan.features) 
                          ? plan.features.map((feature, idx) => (
                              <li key={idx}>✓ {typeof feature === 'string' ? feature : feature.featureName || 'Feature'}</li>
                            ))
                          : typeof plan.features === 'string'
                          ? plan.features.split(',').map((feature, idx) => (
                              <li key={idx}>✓ {feature.trim()}</li>
                            ))
                          : <li>✓ Basic features included</li>
                      )}
                    </ul>
                    {selectedPlan?.planId === plan.planId && (
                      <div className="selected-indicator">✓ Selected</div>
                    )}
                  </div>
                ))}
              </div>

              {selectedVersion && (
                <div className="version-details">
                  <h4>Selected Version</h4>
                  <div className="version-info">
                    <p><strong>Version:</strong> {selectedVersion.versionNumber || 'Current'}</p>
                    <p><strong>Trial Days:</strong> {selectedVersion.trialDays || 0}</p>
                    {selectedVersion.priceAnnually && (
                      <div className="billing-cycle-info">
                        <p>
                          <strong>Monthly:</strong> ₹{selectedVersion.priceMonthly}
                        </p>
                        <p>
                          <strong>Annual:</strong> ₹{selectedVersion.priceAnnually}
                          <span className="savings">
                            Save {Math.round((1 - selectedVersion.priceAnnually / (selectedVersion.priceMonthly * 12)) * 100)}%
                          </span>
                        </p>
                      </div>
                    )}
                  </div>
                </div>
              )}

              <div className="action-buttons">
                <Button
                  type="button"
                  label="Continue"
                  onClick={handleContinuePlan}
                  disabled={!selectedVersion}
                  fullWidth
                  size="lg"
                />
              </div>
            </>
          )}
        </div>
      </AuthLayout>
    )
  }

  // Step 2: Registration
  if (step === 2) {
    return (
      <AuthLayout
        title="Complete Your Registration"
        subtitle="Create your hostel management account to get started"
      >
        <form onSubmit={handleRegister} className="registration-form">
          {apiError && <Alert tone="error">{apiError}</Alert>}

          <div className="selected-plan-info">
            <p className="plan-confirmation">
              You are registering for <strong>{selectedPlan?.planName}</strong> plan
              {selectedVersion?.trialDays > 0 && (
                <span className="trial-info"> with {selectedVersion.trialDays} days free trial</span>
              )}
            </p>
          </div>

          <FormInput
            label="Display Name"
            name="displayName"
            type="text"
            value={formData.displayName}
            onChange={handleChange}
            placeholder="Your Hostel Name"
            required
            error={errors.displayName}
          />

          <FormInput
            label="Username"
            name="username"
            type="text"
            value={formData.username}
            onChange={handleChange}
            placeholder="Choose a unique username"
            required
            error={errors.username}
          />

          <FormInput
            label="Phone Number"
            name="phoneNumber"
            type="tel"
            inputMode="numeric"
            value={formData.phoneNumber}
            onChange={(e) => {
              const digits = e.target.value.replace(/\D/g, '').slice(0, 10)
              handleChange({ target: { name: 'phoneNumber', value: digits } })
            }}
            placeholder="9876543210"
            maxLength={10}
            required
            error={errors.phoneNumber}
          />

          <FormSelect
            label="Billing Cycle"
            name="billingCycle"
            value={billingCycle}
            onChange={(e) => setBillingCycle(e.target.value)}
            options={billingCycleOptions}
            required
          />

          <div className="grid gap-3 sm:grid-cols-2">
            <FormInput
              label="Password"
              name="password"
              type="password"
              value={formData.password}
              onChange={handleChange}
              placeholder="Minimum 8 characters"
              required
              error={errors.password}
            />

            <FormInput
              label="Confirm Password"
              name="confirmPassword"
              type="password"
              value={formData.confirmPassword}
              onChange={handleChange}
              placeholder="Repeat your password"
              required
              error={errors.confirmPassword}
            />
          </div>

          <div className="form-actions">
            <Button
              type="button"
              label="← Back"
              onClick={handleBackToPlans}
              variant="secondary"
              fullWidth
            />
            <Button
              type="submit"
              label="Continue"
              loading={loading}
              fullWidth
            />
          </div>
        </form>
      </AuthLayout>
    )
  }

  // Step 3: Payment (if required)
  if (step === 3) {
    return (
      <SubscriptionCheckout
        versionId={selectedVersion?.versionId}
        billingCycle={billingCycle}
        plan={selectedPlan}
      />
    )
  }
}

// Subscription Checkout Component
const SubscriptionCheckout = ({ versionId, billingCycle, plan }) => {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(false)
  const [apiError, setApiError] = useState('')
  const [paymentData, setPaymentData] = useState(null)
  const [verifying, setVerifying] = useState(false)

  const handleCreateOrder = async () => {
    setLoading(true)
    setApiError('')

    try {
      const response = await subscriptionService.createPaymentOrder({
        versionId,
        billingCycle,
        couponCode: null,
      })

      if (response.data && response.data.data) {
        setPaymentData(response.data.data)
        // Initialize Razorpay
        initializeRazorpay(response.data.data)
      }
    } catch (error) {
      setApiError(error.response?.data?.message || 'Failed to create payment order')
    } finally {
      setLoading(false)
    }
  }

  const initializeRazorpay = (orderData) => {
    const options = {
      key: process.env.REACT_APP_RAZORPAY_KEY_ID || orderData.razorpayKey,
      amount: orderData.amount,
      currency: 'INR',
      order_id: orderData.orderId,
      handler: (response) => handlePaymentSuccess(response),
      prefill: {
        email: sessionStorage.getItem('email') || '',
        contact: sessionStorage.getItem('phone') || '',
      },
      theme: {
        color: '#0284c7',
      },
    }

    const Razorpay = window.Razorpay
    const rzp = new Razorpay(options)
    rzp.open()
  }

  const handlePaymentSuccess = async (response) => {
    setVerifying(true)
    setApiError('')

    try {
      const verifyResponse = await subscriptionService.verifyPayment({
        orderId: paymentData.orderId,
        paymentId: response.razorpay_payment_id,
        signature: response.razorpay_signature,
        versionId,
        billingCycle,
      })

      if (verifyResponse.data && verifyResponse.data.data && verifyResponse.data.data.verified) {
        // Payment successful, redirect to login
        navigate('/login', {
          state: {
            message: 'Payment successful! Your subscription is now active. Please sign in.',
            username: sessionStorage.getItem('username'),
          },
        })
      } else {
        setApiError('Payment verification failed. Please try again.')
      }
    } catch (error) {
      setApiError(error.response?.data?.message || 'Payment verification failed')
    } finally {
      setVerifying(false)
    }
  }

  return (
    <AuthLayout
      title="Complete Your Payment"
      subtitle="Secure payment to activate your subscription"
    >
      <div className="checkout-container">
        {apiError && <Alert tone="error">{apiError}</Alert>}

        <div className="order-summary">
          <h3>Order Summary</h3>
          <div className="summary-item">
            <span>Plan:</span>
            <strong>{plan?.planName}</strong>
          </div>
          <div className="summary-item">
            <span>Billing Cycle:</span>
            <strong>{billingCycle}</strong>
          </div>
          <div className="summary-item total">
            <span>Total Amount:</span>
            <strong>₹{paymentData?.amount ? paymentData.amount / 100 : 'Loading...'}</strong>
          </div>
        </div>

        <Button
          type="button"
          label={verifying ? 'Verifying...' : 'Proceed to Payment'}
          onClick={handleCreateOrder}
          loading={loading || verifying}
          fullWidth
          size="lg"
          disabled={loading || verifying}
        />

        <p className="payment-info">
          You will be redirected to Razorpay to complete the payment securely.
        </p>
      </div>
    </AuthLayout>
  )
}

export default OwnerRegistration
