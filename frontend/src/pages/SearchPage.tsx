import { useEffect, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, type AlbumSearchResult } from '../api'

export default function SearchPage() {
  // Keep the query in the URL so the back button returns to the same results
  const [params, setParams] = useSearchParams()
  const q = params.get('q') ?? ''
  const artist = params.get('artist') ?? ''

  const [qInput, setQInput] = useState(q)
  const [artistInput, setArtistInput] = useState(artist)
  const [results, setResults] = useState<AlbumSearchResult[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (!q) {
      setResults(null)
      return
    }
    let cancelled = false
    setLoading(true)
    setError(null)
    api
      .search(q, artist)
      .then((r) => !cancelled && setResults(r))
      .catch((err) => !cancelled && setError(err.message))
      .finally(() => !cancelled && setLoading(false))
    return () => {
      cancelled = true
    }
  }, [q, artist])

  function onSubmit(e: FormEvent) {
    e.preventDefault()
    const next: Record<string, string> = { q: qInput.trim() }
    if (artistInput.trim()) next.artist = artistInput.trim()
    setParams(next)
  }

  return (
    <div>
      <h2>Search albums</h2>
      <form onSubmit={onSubmit}>
        <input placeholder="Album title" value={qInput} onChange={(e) => setQInput(e.target.value)} required />{' '}
        <input placeholder="Artist (optional)" value={artistInput} onChange={(e) => setArtistInput(e.target.value)} />{' '}
        <button type="submit">Search</button>
      </form>

      {loading && <p>Searching…</p>}
      {error && <p style={{ color: 'red' }}>{error}</p>}
      {results && !loading && results.length === 0 && <p>No results.</p>}
      {results && !loading && results.length > 0 && (
        <table cellPadding={4}>
          <thead>
            <tr>
              <th></th>
              <th align="left">Title</th>
              <th align="left">Artist</th>
              <th align="left">Type</th>
              <th align="left">Released</th>
            </tr>
          </thead>
          <tbody>
            {results.map((a) => (
              <tr key={a.releaseGroupMbid}>
                <td>
                  <img src={a.coverUrl} width={50} height={50} alt="" loading="lazy" />
                </td>
                <td>
                  <Link to={`/album/${a.releaseGroupMbid}`}>{a.title}</Link>
                </td>
                <td>{a.artistCredit}</td>
                <td>{a.primaryType ?? ''}</td>
                <td>{a.releaseDate ?? ''}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}
