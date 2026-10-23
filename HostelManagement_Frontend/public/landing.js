// API Base URL - adjust based on environment
const API_BASE_URL = window.location.hostname === 'localhost' 
    ? 'http://localhost:8080' 
    : `${window.location.protocol}//${window.location.hostname}:8080`;

// Fetch and display subscription plans
async function loadSubscriptionPlans() {
    const pricingGrid = document.querySelector('.pricing-grid');
    if (pricingGrid) {
        pricingGrid.innerHTML = '<p class="pricing-status">Loading subscription plans...</p>';
    }

    try {
        console.log('Fetching subscription plans from:', `${API_BASE_URL}/owner/subscription/plans`);
        const response = await fetch(`${API_BASE_URL}/owner/subscription/plans`, {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json'
            },
            credentials: 'include'
        });
        
        if (!response.ok) {
            console.error('Failed to fetch plans:', response.status, response.statusText);
            showPricingMessage('Subscription plans are currently unavailable.');
            return;
        }
        
        const plans = await response.json();
        console.log('Successfully fetched plans:', plans);
        
        renderPricingPlans(Array.isArray(plans) ? plans : []);
    } catch (error) {
        console.error('Error loading subscription plans:', error);
        showPricingMessage('Subscription plans are currently unavailable.');
    }
}

function showPricingMessage(message) {
    const pricingGrid = document.querySelector('.pricing-grid');
    if (pricingGrid) {
        pricingGrid.innerHTML = '';
        const status = document.createElement('p');
        status.className = 'pricing-status';
        status.textContent = message;
        pricingGrid.appendChild(status);
    }
}

// Render pricing cards with actual plan data
function renderPricingPlans(plans) {
    const pricingGrid = document.querySelector('.pricing-grid');
    if (!pricingGrid) {
        console.error('Pricing grid container not found');
        return;
    }
    
    pricingGrid.innerHTML = '';

    if (plans.length === 0) {
        showPricingMessage('No subscription plans are currently available.');
        return;
    }
    
    // Sort plans by monthly price
    const sortedPlans = [...plans].sort((a, b) => {
        const priceA = a.priceMonthly == null ? Number.POSITIVE_INFINITY : Number(a.priceMonthly);
        const priceB = b.priceMonthly == null ? Number.POSITIVE_INFINITY : Number(b.priceMonthly);
        return priceA - priceB;
    });
    
    // Render each plan
    sortedPlans.forEach((plan, index) => {
        const card = createPricingCard(plan, index);
        pricingGrid.appendChild(card);
    });
}

// Create a pricing card element from plan data
function createPricingCard(plan, index) {
    const card = document.createElement('div');
    card.className = 'pricing-card';
    
    // Mark the most popular plan (usually the middle one or Pro tier)
    const planName = plan.planName || plan.name || '';
    if (planName.toLowerCase().includes('pro') || index === 1) {
        card.classList.add('featured');
    }

    const monthlyPrice = plan.priceMonthly == null ? null : Number(plan.priceMonthly);
    const annualPrice = plan.priceAnnual ? parseFloat(plan.priceAnnual) : 0;
    const planSlug = plan.slug || plan.planSlug || planName.toLowerCase().replace(/\s+/g, '-');

    // Build features list from plan features
    const featuresList = (plan.features || [])
        .map(feature => `<li>${feature.isIncluded === false ? '❌' : '✅'} ${feature.featureName}</li>`)
        .join('');

    card.innerHTML = `
        <div class="pricing-header">
            <h3>${planName}</h3>
            ${planName.toLowerCase().includes('pro') ? '<div class="pricing-badge-top">Most Popular</div>' : ''}
            <div class="pricing-price">
                ${monthlyPrice == null || !Number.isFinite(monthlyPrice) ? '<span class="amount">Price unavailable</span>' : `<span class="currency">₹</span><span class="amount">${monthlyPrice}</span><span class="period">/month</span>`}
            </div>
            ${annualPrice > 0 ? `<div class="pricing-annual">₹${annualPrice}/year</div>` : ''}
            ${plan.description ? `<p class="pricing-description">${plan.description}</p>` : ''}
        </div>
        <ul class="pricing-features">
            ${featuresList}
        </ul>
        <a href="/register-owner?plan=${planSlug}" class="btn-primary">Choose ${planName}</a>
    `;
    
    return card;
}

// Load plans when DOM is ready
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', loadSubscriptionPlans);
} else {
    loadSubscriptionPlans();
}

// Smooth scrolling for anchor links
document.querySelectorAll('a[href^="#"]').forEach(anchor => {
    anchor.addEventListener('click', function (e) {
        e.preventDefault();
        const target = document.querySelector(this.getAttribute('href'));
        if (target) {
            target.scrollIntoView({
                behavior: 'smooth',
                block: 'start'
            });
        }
    });
});

// Navbar scroll effect
let lastScroll = 0;
const navbar = document.querySelector('.navbar');

window.addEventListener('scroll', () => {
    const currentScroll = window.pageYOffset;
    
    if (currentScroll > 100) {
        navbar.style.boxShadow = '0 4px 6px -1px rgb(0 0 0 / 0.1)';
    } else {
        navbar.style.boxShadow = 'none';
    }
    
    lastScroll = currentScroll;
});

// Animate elements on scroll
const observerOptions = {
    threshold: 0.1,
    rootMargin: '0px 0px -50px 0px'
};

const observer = new IntersectionObserver((entries) => {
    entries.forEach(entry => {
        if (entry.isIntersecting) {
            entry.target.style.opacity = '1';
            entry.target.style.transform = 'translateY(0)';
        }
    });
}, observerOptions);

// Observe all feature cards, pricing cards, etc.
document.querySelectorAll('.feature-card, .pricing-card, .role-card, .faq-item').forEach(el => {
    el.style.opacity = '0';
    el.style.transform = 'translateY(20px)';
    el.style.transition = 'opacity 0.6s ease, transform 0.6s ease';
    observer.observe(el);
});

// Track CTA button clicks
document.querySelectorAll('.btn-primary, .btn-secondary').forEach(button => {
    button.addEventListener('click', (e) => {
        // Analytics tracking would go here
        console.log('Button clicked:', button.textContent);
    });
});

// FAQ accordion (if needed in future)
document.querySelectorAll('.faq-item').forEach(item => {
    item.addEventListener('click', () => {
        item.classList.toggle('active');
    });
});

// Mobile menu toggle (for future implementation)
const createMobileMenu = () => {
    const navLinks = document.querySelector('.nav-links');
    const menuButton = document.createElement('button');
    menuButton.className = 'mobile-menu-button';
    menuButton.innerHTML = '☰';
    menuButton.style.display = 'none';
    
    if (window.innerWidth <= 768) {
        menuButton.style.display = 'block';
        document.querySelector('.nav-content').insertBefore(
            menuButton,
            document.querySelector('.nav-actions')
        );
    }
    
    menuButton.addEventListener('click', () => {
        navLinks.classList.toggle('mobile-open');
    });
};

// Initialize on load
window.addEventListener('load', () => {
    createMobileMenu();
});

// Pricing plan selection tracking
document.querySelectorAll('.pricing-card a').forEach(link => {
    link.addEventListener('click', (e) => {
        const plan = link.closest('.pricing-card').querySelector('h3').textContent;
        console.log('Selected plan:', plan);
        // Send to analytics
    });
});

// Form validation (if forms are added)
const validateEmail = (email) => {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
};

// Add loading state to buttons
document.querySelectorAll('a[href^="/register"], a[href^="/login"]').forEach(link => {
    link.addEventListener('click', (e) => {
        const button = e.currentTarget;
        button.style.opacity = '0.7';
        button.style.pointerEvents = 'none';
        
        // Reset after navigation
        setTimeout(() => {
            button.style.opacity = '1';
            button.style.pointerEvents = 'auto';
        }, 2000);
    });
});

// Testimonial slider (placeholder for future)
const initTestimonialSlider = () => {
    // Implementation for testimonial carousel
};

// Stats counter animation
const animateStats = () => {
    const stats = document.querySelectorAll('.stat-value');
    
    stats.forEach(stat => {
        const target = parseInt(stat.textContent.replace(/[^0-9]/g, ''));
        const suffix = stat.textContent.replace(/[0-9]/g, '');
        let current = 0;
        const increment = target / 50;
        
        const updateCounter = () => {
            if (current < target) {
                current += increment;
                stat.textContent = Math.ceil(current) + suffix;
                requestAnimationFrame(updateCounter);
            } else {
                stat.textContent = target + suffix;
            }
        };
        
        // Start animation when in viewport
        const statObserver = new IntersectionObserver((entries) => {
            entries.forEach(entry => {
                if (entry.isIntersecting) {
                    updateCounter();
                    statObserver.unobserve(entry.target);
                }
            });
        });
        
        statObserver.observe(stat);
    });
};

// Initialize stats animation
animateStats();

// Console welcome message
console.log('%c🏢 HostelHub', 'font-size: 24px; font-weight: bold; color: #0F172A;');
console.log('%cModern Hostel Management Platform', 'font-size: 14px; color: #64748B;');
console.log('%cInterested in our API? Contact us at api@hostelhub.com', 'font-size: 12px; color: #38BDF8;');
