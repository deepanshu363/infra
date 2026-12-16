import { FaChevronRight } from 'react-icons/fa';
import { Join } from '../../../Utility/Join';
import { Link, useLocation } from 'wouter';
import { parseLocation } from '../../../../utilities/breadcrumbs';
import { useEffect } from 'react';

/**
 * Displays the breadcrumbs in the header of the page
 */
export const Breadcrumbs = () => {
  const [location] = useLocation();
  const parsed = parseLocation(location);
  const title = parsed.map(part => part.children).join(' > ');
  useEffect(() => {
    document.title = title;
  }, [title]);
  const crumbs = parsed.map(part => (
    <Link
      key={part.to}
      to={part.to}
      className="text-white"
      style={{ marginLeft: 5, cursor: 'pointer' }}
    >
      {part.children}
    </Link>
  ));
  return (
    <div style={{ display: 'flex', alignSelf: 'center', whiteSpace: 'nowrap', overflow: 'hidden' }}>
      <Join glue={<FaChevronRight style={{ marginLeft: 5, alignSelf: 'center' }} />}>{crumbs}</Join>
    </div>
  );
};
