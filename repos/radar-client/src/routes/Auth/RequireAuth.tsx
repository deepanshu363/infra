import { ErrorBoundary } from '../Common/ErrorBoundary';
import { getToken } from '../../utilities/cookies';
import { useLocation } from 'wouter';
import { WithChildrenProps } from '../Utility/WithChildrenProps';
import { WithNavigation } from '../Navigation/WithNavigation';
import { WithUser } from './WithUser';

/**
 * Wrapper for routes that require the user to be authenticated.
 * It will either display the page with the navigation menu or
 * redirect the user to the login page.
 */
export const RequireAuth = ({ children }: WithChildrenProps) => {
  const [location] = useLocation();
  const token = getToken();
  if (location.toLowerCase().startsWith('/auth')) {
    // Authentication routes are rendered by other components
    return null;
  } else if (token) {
    // If a token is available, it is assumed that it is valid.
    // It will be invalidated if the server ever respons with HTTP 401.
    return (
      <ErrorBoundary>
        <WithNavigation>
          <WithUser>{children}</WithUser>
        </WithNavigation>
      </ErrorBoundary>
    );
  } else {
    // No token is available. Redirect the user to the sign-in page,
    // while preserving the current location.
    const next = encodeURIComponent(window.location.pathname + window.location.hash);
    window.history.pushState(null, '', `/Auth/SignIn?Next=${next}`);
    return null;
  }
};
