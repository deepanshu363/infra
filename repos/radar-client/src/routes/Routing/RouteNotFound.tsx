import { Link } from 'wouter';
import { MdErrorOutline } from 'react-icons/md';
import { Page } from '../Common/Layout/Page';
import { WIDTH } from '../../styles/sizes';

/**
 * 404 😢
 */
export const RouteNotFound = () => (
  <Page minWidth={WIDTH.regular} style={{ textAlign: 'center' }}>
    <h1 style={{ marginTop: 20 }}>
      <MdErrorOutline className="text-danger" />
    </h1>
    <h2 style={{ marginTop: -10 }}>Page not found</h2>
    <h4>
      Go to the <Link to="/">home page</Link>
    </h4>
  </Page>
);
