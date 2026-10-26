import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import Swal from 'sweetalert2'
import subscriptionService from '../../services/subscriptionService'
import './Landing.css'

const normalizePlan = (plan) => ({
  ...plan,
  planId: plan.planId || plan.id,
  planName: plan.planName || plan.name,
  priceAnnually: plan.priceAnnually ?? plan.priceAnnual,
})

const sortPlans = (plans) => plans.sort((a, b) => {
  const priceA = a.priceMonthly == null ? Number.POSITIVE_INFINITY : Number(a.priceMonthly)
  const priceB = b.priceMonthly == null ? Number.POSITIVE_INFINITY : Number(b.priceMonthly)
  return priceA - priceB
})

export default function Landing() {
  const navigate = useNavigate()
  const [plans, setPlans] = useState([])
  const [loading, setLoading] = useState(true)
  const [startingFreeTrial, setStartingFreeTrial] = useState(false)

  useEffect(() => {
    // Fetch subscription plans from API
    const fetchPlans = async () => {
      try {
        const response = await subscriptionService.getSubscriptionPlans()
        const data = (response.data?.data || response.data || []).map(normalizePlan)
        setPlans(sortPlans(data))
      } catch (error) {
        console.error('Error fetching plans:', error)
        setPlans([])
      } finally {
        setLoading(false)
      }
    }

    fetchPlans()
  }, [])

  const handleStartFreeTrial = async () => {
    setStartingFreeTrial(true)

    try {
      let availablePlans = plans
      if (loading || availablePlans.length === 0) {
        const response = await subscriptionService.getSubscriptionPlans()
        availablePlans = (response.data?.data || response.data || []).map(normalizePlan)
        setPlans(sortPlans([...availablePlans]))
      }

      const defaultFreePlan = availablePlans.find((plan) =>
        plan.isDefaultPlan === true 
      // &&
      //   Number(plan.priceMonthly) === 0 &&
      //   (plan.priceAnnually == null || Number(plan.priceAnnually) === 0)
      )

      if (!defaultFreePlan?.planId) {
        await Swal.fire({
          icon: 'info',
          title: 'No free Plan configured',
          text: 'Please contact the administrator to configure a default free plan.',
          confirmButtonText: 'OK',
        })
        return
      }

      navigate(`/register-owner?planId=${encodeURIComponent(defaultFreePlan.planId)}`, {
        state: { selectedPlan: defaultFreePlan },
      })
    } catch (error) {
      console.error('Unable to start free trial:', error)
      await Swal.fire({
        icon: 'info',
        title: 'No free Plan configured',
        text: 'Please try again later or contact the administrator.',
        confirmButtonText: 'OK',
      })
    } finally {
      setStartingFreeTrial(false)
    }
  }

  useEffect(() => {
    // Smooth scrolling for anchor links
    document.querySelectorAll('a[href^="#"]').forEach(anchor => {
      anchor.addEventListener('click', function (e) {
        e.preventDefault()
        const target = document.querySelector(this.getAttribute('href'))
        if (target) {
          target.scrollIntoView({
            behavior: 'smooth',
            block: 'start'
          })
        }
      })
    })

    // Navbar scroll effect
    const navbar = document.querySelector('.navbar')
    const handleScroll = () => {
      const currentScroll = window.pageYOffset
      if (currentScroll > 100) {
        navbar.style.boxShadow = '0 4px 6px -1px rgb(0 0 0 / 0.1)'
      } else {
        navbar.style.boxShadow = 'none'
      }
    }
    window.addEventListener('scroll', handleScroll)

    // Animate elements on scroll
    const observerOptions = {
      threshold: 0.1,
      rootMargin: '0px 0px -50px 0px'
    }

    const observer = new IntersectionObserver((entries) => {
      entries.forEach(entry => {
        if (entry.isIntersecting) {
          entry.target.style.opacity = '1'
          entry.target.style.transform = 'translateY(0)'
        }
      })
    }, observerOptions)

    // Observe all feature cards, pricing cards, etc.
    document.querySelectorAll('.feature-card, .pricing-card, .role-card, .faq-item').forEach(el => {
      el.style.opacity = '0'
      el.style.transform = 'translateY(20px)'
      el.style.transition = 'opacity 0.6s ease, transform 0.6s ease'
      observer.observe(el)
    })

    // Stats counter animation
    const animateStats = () => {
      const stats = document.querySelectorAll('.stat-value')
      
      stats.forEach(stat => {
        const target = parseInt(stat.textContent.replace(/[^0-9]/g, ''))
        const suffix = stat.textContent.replace(/[0-9]/g, '')
        let current = 0
        const increment = target / 50
        
        const updateCounter = () => {
          if (current < target) {
            current += increment
            stat.textContent = Math.ceil(current) + suffix
            requestAnimationFrame(updateCounter)
          } else {
            stat.textContent = target + suffix
          }
        }
        
        // Start animation when in viewport
        const statObserver = new IntersectionObserver((entries) => {
          entries.forEach(entry => {
            if (entry.isIntersecting) {
              updateCounter()
              statObserver.unobserve(entry.target)
            }
          })
        })
        
        statObserver.observe(stat)
      })
    }

    animateStats()

    return () => {
      window.removeEventListener('scroll', handleScroll)
    }
  }, [])

  const handleNavClick = (e) => {
    const href = e.currentTarget.getAttribute('href')
    if (href?.startsWith('/')) {
      e.preventDefault()
      navigate(href)
    }
  }

  return (
    <div className="landing-page">
      {/* Navigation */}
      <nav className="navbar">
        <div className="container">
          <div className="nav-content">
            <div className="logo">
              <svg width="32" height="32" viewBox="0 0 32 32" fill="none">
                <rect width="32" height="32" rx="8" fill="#0F172A" />
                <path d="M8 12h16M8 16h16M8 20h16" stroke="#38BDF8" strokeWidth="2" strokeLinecap="round" />
              </svg>
              <span>HostelHub</span>
            </div>
            <div className="nav-links">
              <a href="#features">Features</a>
              <a href="#how-it-works">How It Works</a>
              <a href="#pricing">Pricing</a>
              <a href="#faq">FAQ</a>
            </div>
            <div className="nav-actions">
              <a href="/login" className="btn-secondary">Sign In</a>
              <a href="#pricing" className="btn-primary">Choose Plan & Register</a>
              <a href="/register" className="btn-secondary" style={{fontSize: '0.875rem'}}>Other Roles</a>
            </div>
          </div>
        </div>
      </nav>

      {/* Hero Section */}
      <section className="hero">
        <div className="container">
          <div className="hero-content">
            <div className="hero-text">
              <div className="badge">🚀 Now with Automated Rent Reminders</div>
              <h1>Manage Your Hostels Like a Pro</h1>
              <p className="hero-subtitle">
                Streamline rent collection, automate reminders, and manage tenants from a single powerful dashboard. 
                Built for modern hostel owners.
              </p>
              <div className="hero-cta">
                <button type="button" onClick={handleStartFreeTrial} disabled={startingFreeTrial} className="btn-primary btn-large" style={{ border: 'none', cursor: startingFreeTrial ? 'wait' : 'pointer' }}>
                  {startingFreeTrial ? 'Loading plan...' : 'Start Free Trial'}
                  <svg width="20" height="20" viewBox="0 0 20 20" fill="none">
                    <path d="M7.5 15l5-5-5-5" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
                  </svg>
                </button>
                <a href="#demo" className="btn-secondary btn-large">
                  Watch Demo
                  <svg width="20" height="20" viewBox="0 0 20 20" fill="none">
                    <path d="M8 6l6 4-6 4V6z" fill="currentColor" />
                  </svg>
                </a>
              </div>
            </div>
            <div className="hero-image">
              <div className="dashboard-mockup">
                <div className="mockup-header">
                  <div className="mockup-dots">
                    <span></span><span></span><span></span>
                  </div>
                  <div className="mockup-title">Owner Dashboard</div>
                </div>
                <div className="mockup-content">
                  <div className="mockup-sidebar">
                    <div className="mockup-menu-item active">📊 Dashboard</div>
                    <div className="mockup-menu-item">🏢 Hostels</div>
                    <div className="mockup-menu-item">👥 Tenants</div>
                    <div className="mockup-menu-item">💰 Payments</div>
                    <div className="mockup-menu-item">📄 Agreements</div>
                  </div>
                  <div className="mockup-main">
                    <div className="mockup-card">
                      <div className="mockup-card-title">Monthly Revenue</div>
                      <div className="mockup-card-value">—</div>
                      <div className="mockup-chart"></div>
                    </div>
                    <div className="mockup-card">
                      <div className="mockup-card-title">Pending Payments</div>
                      <div className="mockup-card-value">—</div>
                      <div className="mockup-list">
                        <div className="mockup-list-item"></div>
                        <div className="mockup-list-item"></div>
                        <div className="mockup-list-item"></div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Features Section */}
      <section id="features" className="features">
        <div className="container">
          <div className="section-header">
            <h2>Everything You Need to Manage Hostels</h2>
            <p>Powerful features designed for modern hostel management</p>
          </div>
          <div className="features-grid">
            <div className="feature-card">
              <div className="feature-icon">💰</div>
              <h3>Smart Payment Collection</h3>
              <p>Accept payments via Razorpay with both online and cash options. OTP verification for cash payments ensures security.</p>
              <ul className="feature-list">
                <li>Online payments via Razorpay</li>
                <li>Cash payment with OTP verification</li>
                <li>Installment tracking</li>
                <li>Payment history & receipts</li>
              </ul>
            </div>

            <div className="feature-card">
              <div className="feature-icon">🔔</div>
              <h3>Automated Rent Reminders</h3>
              <p>Never chase tenants again. Automated SMS and email reminders sent at the right time with customizable templates.</p>
              <ul className="feature-list">
                <li>5 days before due date</li>
                <li>On due date reminder</li>
                <li>Overdue payment alerts</li>
                <li>Custom SMS templates (PRO)</li>
              </ul>
            </div>

            <div className="feature-card">
              <div className="feature-icon">📄</div>
              <h3>Digital Agreements</h3>
              <p>Create, send, and manage rental agreements digitally. QR code activation for seamless tenant onboarding.</p>
              <ul className="feature-list">
                <li>Customizable agreement plans</li>
                <li>QR code activation</li>
                <li>Digital signatures</li>
                <li>Automatic plan snapshots</li>
              </ul>
            </div>

            <div className="feature-card">
              <div className="feature-icon">🏢</div>
              <h3>Multi-Hostel Management</h3>
              <p>Manage multiple hostels, floors, and rooms from a single dashboard. Perfect for growing businesses.</p>
              <ul className="feature-list">
                <li>Unlimited hostels (PRO+)</li>
                <li>Floor & room organization</li>
                <li>Occupancy tracking</li>
                <li>Facility management</li>
              </ul>
            </div>

            <div className="feature-card">
              <div className="feature-icon">👥</div>
              <h3>Tenant Portal</h3>
              <p>Give tenants a self-service portal to view payments, make payments, and access their agreement details.</p>
              <ul className="feature-list">
                <li>Payment dashboard</li>
                <li>Payment history</li>
                <li>Agreement viewer</li>
                <li>Payment reminders</li>
              </ul>
            </div>

            <div className="feature-card">
              <div className="feature-icon">📊</div>
              <h3>Analytics & Reports</h3>
              <p>Track revenue, occupancy, and payment trends with comprehensive analytics and reporting tools.</p>
              <ul className="feature-list">
                <li>Revenue tracking</li>
                <li>Collection reports</li>
                <li>Occupancy analytics</li>
                <li>Overdue tracking</li>
              </ul>
            </div>
          </div>
        </div>
      </section>

      {/* How It Works */}
      <section id="how-it-works" className="how-it-works">
        <div className="container">
          <div className="section-header">
            <h2>How It Works</h2>
            <p>Get started in minutes, not hours</p>
          </div>
          <div className="steps">
            <div className="step">
              <div className="step-number">1</div>
              <div className="step-content">
                <h3>Create Your Hostel</h3>
                <p>Add your hostel details, floors, and rooms. Set up facilities and amenities.</p>
              </div>
            </div>
            <div className="step-connector"></div>
            <div className="step">
              <div className="step-number">2</div>
              <div className="step-content">
                <h3>Create Agreement Plans</h3>
                <p>Define rent, payment schedules, rules, and facilities. Create custom plans for different room types.</p>
              </div>
            </div>
            <div className="step-connector"></div>
            <div className="step">
              <div className="step-number">3</div>
              <div className="step-content">
                <h3>Onboard Tenants</h3>
                <p>Create agreements and send QR codes. Tenants activate via mobile and make initial payment.</p>
              </div>
            </div>
            <div className="step-connector"></div>
            <div className="step">
              <div className="step-number">4</div>
              <div className="step-content">
                <h3>Automate Everything</h3>
                <p>Sit back as reminders are sent automatically and payments are tracked in real-time.</p>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Pricing Section */}
      <section id="pricing" className="pricing">
        <div className="container">
          <div className="section-header">
            <h2>Simple, Transparent Pricing</h2>
            <p>Choose the plan that fits your business</p>
          </div>
          <div className="pricing-grid">
            {loading ? (
              <div style={{ gridColumn: '1 / -1', textAlign: 'center', padding: '2rem' }}>
                <p>Loading plans...</p>
              </div>
            ) : plans.length > 0 ? (
              plans.map((plan, index) => (
                <div key={plan.planId} className={`pricing-card ${plan.planName?.toLowerCase().includes('pro') || index === 1 ? 'featured' : ''}`}>
                  <div className="pricing-header">
                    <h3>{plan.planName}</h3>
                    {plan.planName?.toLowerCase().includes('pro') && (
                      <div className="pricing-badge-top">Most Popular</div>
                    )}
                    <div className="pricing-price">
                      {plan.priceMonthly == null || !Number.isFinite(Number(plan.priceMonthly)) ? (
                        <span className="amount">Price unavailable</span>
                      ) : (
                        <>
                          <span className="currency">₹</span>
                          <span className="amount">{Math.floor(Number(plan.priceMonthly))}</span>
                          <span className="period">/month</span>
                        </>
                      )}
                    </div>
                    {plan.priceAnnually > 0 && (
                      <div className="pricing-annual">₹{Math.floor(plan.priceAnnually)}/year</div>
                    )}
                    {plan.priceQuarterly > 0 && (
                      <div className="pricing-annual">₹{Math.floor(plan.priceQuarterly)}/quarter</div>
                    )}
                    {plan.description && <p className="pricing-description">{plan.description}</p>}
                  </div>
                  <ul className="pricing-features">
                    {plan.features && plan.features.length > 0 ? (
                      plan.features.map((feature, idx) => (
                        <li key={idx}>
                          {feature.isIncluded ? '✅' : '❌'} {feature.featureName}
                        </li>
                      ))
                    ) : null}
                  </ul>
                  <button 
                    onClick={() => navigate(`/register-owner?planId=${encodeURIComponent(plan.planId)}`, { state: { selectedPlan: plan } })}
                    className="btn-primary"
                    style={{ width: '100%', border: 'none', cursor: 'pointer', padding: '0.75rem 1rem', borderRadius: '8px' }}
                  >
                    Choose {plan.planName}
                  </button>
                </div>
              ))
            ) : (
              <div style={{ gridColumn: '1 / -1', textAlign: 'center', padding: '2rem' }}>
                <p>No plans available</p>
              </div>
            )}
          </div>
        </div>
      </section>

      {/* User Roles Section */}
      <section className="roles">
        <div className="container">
          <div className="section-header">
            <h2>Built for Everyone</h2>
            <p>Different portals for different needs</p>
          </div>
          <div className="roles-grid">
            <div className="role-card">
              <div className="role-icon">👑</div>
              <h3>Hostel Owners</h3>
              <p>Complete control over your properties</p>
              <ul>
                <li>Manage multiple hostels</li>
                <li>Create and track agreements</li>
                <li>Monitor payments and revenue</li>
                <li>Send automated reminders</li>
                <li>Generate reports</li>
              </ul>
            </div>
            <div className="role-card">
              <div className="role-icon">🏠</div>
              <h3>Tenants</h3>
              <p>Self-service portal for convenience</p>
              <ul>
                <li>View payment schedule</li>
                <li>Make online payments</li>
                <li>Access agreement details</li>
                <li>Receive payment reminders</li>
                <li>Track payment history</li>
              </ul>
            </div>
          </div>
        </div>
      </section>

      {/* FAQ Section */}
      <section id="faq" className="faq">
        <div className="container">
          <div className="section-header">
            <h2>Frequently Asked Questions</h2>
          </div>
          <div className="faq-grid">
            <div className="faq-item">
              <h3>Can I use Razorpay test mode?</h3>
              <p>Yes! The FREE tier includes Razorpay test mode so you can test the entire payment flow without real transactions. Upgrade to BETA or PRO for live payments.</p>
            </div>
            <div className="faq-item">
              <h3>How do automated reminders work?</h3>
              <p>Reminders are sent automatically: 5 days before due date, on due date, and daily after due date for overdue payments. SMS reminders require BETA or higher plan.</p>
            </div>
            <div className="faq-item">
              <h3>Can I customize SMS templates?</h3>
              <p>Yes! PRO and ENTERPRISE plans allow you to create custom SMS templates with dynamic placeholders like tenant name, amount, due date, etc.</p>
            </div>
            <div className="faq-item">
              <h3>How does tenant onboarding work?</h3>
              <p>Create an agreement, generate a QR code, and send it to the tenant. They scan it, review the agreement, make the initial payment, and set their password.</p>
            </div>
            <div className="faq-item">
              <h3>Can tenants pay with cash?</h3>
              <p>Yes! We support both online and cash payments. Cash payments use OTP verification sent to the owner's phone for security.</p>
            </div>
            <div className="faq-item">
              <h3>What happens when I upgrade?</h3>
              <p>Your new features are enabled immediately. All your data remains intact, and you get access to higher limits and premium features.</p>
            </div>
          </div>
        </div>
      </section>

      {/* CTA Section */}
      <section className="cta">
        <div className="container">
          <div className="cta-content">
            <h2>Ready to Modernize Your Hostel Management?</h2>
            <p>Join hundreds of hostel owners who have automated their rent collection</p>
            <div className="cta-buttons">
              <button type="button" onClick={handleStartFreeTrial} disabled={startingFreeTrial} className="btn-primary btn-large" style={{ border: 'none', cursor: startingFreeTrial ? 'wait' : 'pointer' }}>
                {startingFreeTrial ? 'Loading plan...' : 'Start Free Trial'}
              </button>
              <a href="#contact" className="btn-secondary btn-large">Talk to Sales</a>
            </div>
            <p className="cta-note">No credit card required • Free forever plan available</p>
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="footer">
        <div className="container">
          <div className="footer-content">
            <div className="footer-section">
              <div className="footer-logo">
                <svg width="32" height="32" viewBox="0 0 32 32" fill="none">
                  <rect width="32" height="32" rx="8" fill="#0F172A" />
                  <path d="M8 12h16M8 16h16M8 20h16" stroke="#38BDF8" strokeWidth="2" strokeLinecap="round" />
                </svg>
                <span>HostelHub</span>
              </div>
              <p>Modern hostel management platform for the digital age.</p>
            </div>
            <div className="footer-section">
              <h4>Product</h4>
              <a href="#features">Features</a>
              <a href="#pricing">Pricing</a>
              <a href="#demo">Demo</a>
              <a href="/docs">Documentation</a>
            </div>
            <div className="footer-section">
              <h4>Company</h4>
              <a href="/about">About Us</a>
              <a href="/blog">Blog</a>
              <a href="/careers">Careers</a>
              <a href="/contact">Contact</a>
            </div>
            <div className="footer-section">
              <h4>Legal</h4>
              <a href="/privacy">Privacy Policy</a>
              <a href="/terms">Terms of Service</a>
              <a href="/security">Security</a>
            </div>
          </div>
          <div className="footer-bottom">
            <p>&copy; 2026 HostelHub. All rights reserved.</p>
            <div className="footer-social">
              <a href="#" aria-label="Twitter">𝕏</a>
              <a href="#" aria-label="LinkedIn">in</a>
              <a href="#" aria-label="GitHub">⚡</a>
            </div>
          </div>
        </div>
      </footer>
    </div>
  )
}
