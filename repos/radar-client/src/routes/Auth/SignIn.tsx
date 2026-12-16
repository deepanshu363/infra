import logo from '../../images/radar.svg';
import queryString from 'query-string';
import { ConfluenceLink } from '../Common/ConfluenceLink';
import { Form } from './Form';
import { SingleSignOn } from './SingleSignOn';
import { ShowIf } from '../Utility/Show';
import { Message } from '../Common/Message';

/**
 * Redirects to SSO login URL including the callback URL in the returnUrl query parameter
 */
export const SignIn = () => {
  const ldapEnabled = String(import.meta.env.VITE_AUTH_LDAP_ENABLED).toLowerCase() === 'true';
  const ssoEnabled = String(import.meta.env.VITE_AUTH_SSO_ENABLED).toLowerCase() === 'true';
  const query = queryString.parse(window.location.search, { decode: false });
  const next = query.Next || '/';
  let routeBase = import.meta.env.VITE_ROUTE_BASE;
  if (Boolean(routeBase)) {
    routeBase += '/';
  }
  const returnUrl = `${import.meta.env.VITE_SELF_URL}${routeBase}Auth/Callback?Next=${next}`;
  return (
    <div>
      <div className="bg-dark border-bottom border-secondary" style={{ height: 47 }}></div>
      <div style={{ display: 'flex', justifyContent: 'space-around' }}>
        <div
          style={{
            display: 'flex',
            width: 720,
            flexDirection: 'column',
            justifyContent: 'space-around',
            margin: 15,
          }}
        >
          <div style={{ display: 'flex', justifyContent: 'center' }}>
            <h1 style={{ alignSelf: 'center', fontSize: 32, margin: 0 }}>Sign in to Radar</h1>
            <img src={logo} style={{ width: 60, height: 60, margin: 15 }} />
          </div>
          <ShowIf value={!ldapEnabled && !ssoEnabled}>
            <Message variant="danger" style={{ margin: 0 }}>
              There are no active authentication methods.
            </Message>
          </ShowIf>
          <ShowIf value={ldapEnabled}>
            <Form returnUrl={returnUrl} />
          </ShowIf>
          <ShowIf value={ldapEnabled && ssoEnabled}>
            <div style={{ textAlign: 'center', margin: 10 }}>OR</div>
          </ShowIf>
          <ShowIf value={ssoEnabled}>
            <SingleSignOn returnUrl={returnUrl} />
          </ShowIf>
          <div style={{ textAlign: 'right', margin: '15px 0 15px' }}>
            <ConfluenceLink icon url="CONTACT_US">
              View support page on Confluence
            </ConfluenceLink>
          </div>
        </div>
      </div>
    </div>
  );
};
