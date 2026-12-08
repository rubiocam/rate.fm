import { Link, Route, Routes } from 'react-router'
import { useAuth } from './auth'
import AlbumPage from './pages/AlbumPage'
import LoginPage from './pages/LoginPage'
import MyAlbumsPage from './pages/MyAlbumsPage'
import SearchPage from './pages/SearchPage'

export default function App() {
  const { user, logout } = useAuth()

  return (
    <div>
      <nav>
        <b>rate.fm</b> | <Link to="/">Search</Link>
        {user ? (
          <>
            {' '}| <Link to="/me">My albums</Link> | Logged in as <b>{user.username}</b>{' '}
            <button onClick={logout}>Log out</button>
          </>
        ) : (
          <>
            {' '}| <Link to="/login">Log in / Register</Link>
          </>
        )}
      </nav>
      <hr />
      <Routes>
        <Route path="/" element={<SearchPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/album/:mbid" element={<AlbumPage />} />
        <Route path="/me" element={<MyAlbumsPage />} />
        <Route path="*" element={<p>Page not found. <Link to="/">Go to search</Link></p>} />
      </Routes>
    </div>
  )
}
