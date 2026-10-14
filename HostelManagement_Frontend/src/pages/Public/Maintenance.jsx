import { useEffect, useState } from 'react'

export default function Maintenance() {
  const [message, setMessage] = useState('The platform is currently undergoing scheduled maintenance. Please try again shortly.')

  useEffect(() => {
    const storedMessage = sessionStorage.getItem('maintenanceMessage')
    if (storedMessage) setMessage(storedMessage)
  }, [])

  return <main className="relative grid min-h-screen place-items-center overflow-hidden bg-slate-950 px-6 py-16 text-white">
    <div className="absolute -left-24 top-16 h-80 w-80 rounded-full bg-sky-500/20 blur-3xl" />
    <div className="absolute -bottom-28 right-0 h-96 w-96 rounded-full bg-emerald-400/10 blur-3xl" />
    <section className="relative w-full max-w-2xl rounded-[2rem] border border-white/10 bg-white/10 p-8 shadow-2xl backdrop-blur sm:p-12">
      <p className="text-xs font-bold uppercase tracking-[0.3em] text-sky-300">Hostel Management</p>
      <h1 className="mt-5 text-4xl font-bold tracking-tight sm:text-5xl">We are improving the platform.</h1>
      <p className="mt-5 max-w-xl text-lg leading-8 text-slate-300">{message}</p>
      <div className="mt-8 border-t border-white/10 pt-6 text-sm text-slate-400">Please refresh this page later. Administrators can continue to access the system control center.</div>
    </section>
  </main>
}
