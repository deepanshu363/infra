import { Button } from 'react-bootstrap';
import { SHOW_BUILD_NOW_MODAL } from '../../../redux/slices/modals';
import { useProductRouteParams } from '../../../hooks/useRouteParams';
import { useDispatch } from 'react-redux';

/**
 * Displays 'Build Now' button
 */
export const BuildNowButton = () => {
  const dispatch = useDispatch();
  const { product, component } = useProductRouteParams();
  return (
    <Button
      style={{ marginRight: 15 }}
      variant="primary"
      onClick={() => dispatch(SHOW_BUILD_NOW_MODAL({ product, component }))}
    >
      ▶
      <span className="hidden-sm" style={{ whiteSpace: 'nowrap' }}>
        {' '}
        Build now
      </span>
    </Button>
  );
};
