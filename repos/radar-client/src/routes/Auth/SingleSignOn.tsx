import AnimatedEllipses from '../Common/AnimatedEllipses';
import { Button } from 'react-bootstrap';
import { DISABLE_LOGIN } from '../../redux/slices/user';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithReturnUrlProps } from './types';

export const SingleSignOn = ({ returnUrl }: WithReturnUrlProps) => {
  const initialised = useAppSelector(state => state.user.signInForm.initialised);
  const ldapEnabled = String(import.meta.env.VITE_AUTH_LDAP_ENABLED).toLowerCase() === 'true';
  const dispatch = useDispatch();
  const disabled = useAppSelector(state => state.user.signInForm.managing);
  const returnUrlEncoded = btoa(returnUrl);
  const next = `${
    import.meta.env.VITE_API_SERVER
  }Membership/SSOLogin?returnUrl=${returnUrlEncoded}`;
  if (ldapEnabled || initialised) {
    return (
      <Button
        disabled={disabled}
        variant="secondary"
        onClick={() => {
          dispatch(DISABLE_LOGIN());
          window.location.replace(next);
        }}
      >
        Continue with Trellix Skyhigh Okta
      </Button>
    );
  } else {
    window.location.replace(next);
    return (
      <div style={{ textAlign: 'center' }}>
        Redirecting
        <AnimatedEllipses />
      </div>
    );
  }
};
