import { useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router'
import { api, formatScore, type MyAlbumSummary } from '../api'
import { useAuth } from '../auth'

export default function MyAlbumsPage() {
  const { user, loading } = useAuth()
  const [albums, setAlbums] = useState<MyAlbumSummary[] | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!user) return
    api.myAlbums().then(setAlbums).catch((err) => setError(err.message))
  }, [user])

  if (loading) return <p>Loading…</p>
  if (!user) return <Navigate to="/login" replace />
  if (error) return <p style={{ color: 'red' }}>{error}</p>
  if (!albums) return <p>Loading…</p>

  return (
    <div>
      <h2>My albums</h2>
      {albums.length === 0 ? (
        <p>
          You haven't rated anything yet. <Link to="/">Search for an album</Link> to start.
        </p>
      ) : (
        <table cellPadding={4}>
          <thead>
            <tr>
              <th align="left">Album</th>
              <th align="left">Artist</th>
              <th align="left">Your score</th>
              <th align="left">Songs rated</th>
              <th align="left">Last rated</th>
            </tr>
          </thead>
          <tbody>
            {albums.map((a) => (
              <tr key={a.releaseGroupMbid}>
                <td>
                  <Link to={`/album/${a.releaseGroupMbid}`}>{a.title}</Link>
                </td>
                <td>{a.artistCredit}</td>
                <td>{formatScore(a.myAverage)}</td>
                <td>
                  {a.ratedTracks} / {a.totalTracks}
                </td>
                <td>{new Date(a.lastRatedAt).toLocaleString()}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}
