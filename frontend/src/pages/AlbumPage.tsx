import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api, formatLength, formatScore, type AlbumDetail, type Track } from '../api'
import { useAuth } from '../auth'

const SCORES = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]

export default function AlbumPage() {
  const { mbid } = useParams()
  const { user } = useAuth()
  const [album, setAlbum] = useState<AlbumDetail | null>(null)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(() => {
    if (!mbid) return Promise.resolve()
    return api
      .album(mbid)
      .then((a) => {
        setAlbum(a)
        setError(null)
      })
      .catch((err) => setError(err.message))
  }, [mbid])

  // Reload when the album or the logged-in user changes (so "your score" is right)
  useEffect(() => {
    setAlbum(null)
    load()
  }, [load, user?.id])

  if (error) return <p style={{ color: 'red' }}>Could not load album: {error}</p>
  if (!album) return <p>Loading album… (the first time anyone opens an album it takes a few seconds)</p>

  const discs = new Set(album.tracks.map((t) => t.discNumber)).size

  return (
    <div>
      <img src={album.coverUrl} width={250} height={250} alt="" />
      <h2>{album.title}</h2>
      <p>
        {album.artistCredit} · {album.primaryType ?? 'Release'} · {album.releaseDate ?? 'unknown date'}
      </p>
      <p>
        Community score: <b>{formatScore(album.averageScore)}</b>
        {user && (
          <>
            {' '}| Your score: <b>{formatScore(album.myScore)}</b> ({album.myRatedCount} of {album.tracks.length}{' '}
            songs rated)
          </>
        )}
      </p>
      {!user && (
        <p>
          <Link to="/login">Log in</Link> to rate songs.
        </p>
      )}

      <table cellPadding={4}>
        <thead>
          <tr>
            <th align="left">#</th>
            <th align="left">Title</th>
            <th align="left">Length</th>
            <th align="left">Average</th>
            <th align="left">Ratings</th>
            {user && <th align="left">Your rating</th>}
          </tr>
        </thead>
        <tbody>
          {album.tracks.map((t) => (
            <tr key={t.id}>
              <td>{discs > 1 ? `${t.discNumber}-${t.position}` : t.position}</td>
              <td>{t.title}</td>
              <td>{formatLength(t.lengthMs)}</td>
              <td>{formatScore(t.averageScore)}</td>
              <td>{t.ratingCount}</td>
              {user && (
                <td>
                  <RatingPicker track={t} onChanged={load} />
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function RatingPicker({ track, onChanged }: { track: Track; onChanged: () => Promise<void> }) {
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function onChange(value: string) {
    setSaving(true)
    setError(null)
    try {
      if (value === '') await api.unrate(track.id)
      else await api.rate(track.id, Number(value))
      await onChanged() // refresh averages
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <select value={track.myScore ?? ''} onChange={(e) => onChange(e.target.value)} disabled={saving}>
        <option value="">– not rated –</option>
        {SCORES.map((s) => (
          <option key={s} value={s}>
            {s}
          </option>
        ))}
      </select>
      {saving && ' saving…'}
      {error && <span style={{ color: 'red' }}> {error}</span>}
    </>
  )
}
