import { Button } from 'react-bootstrap';
import { CREATE_DOCKER_IMAGE_API } from '../../../redux/epics/docker/createImageEpic';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MdAdd } from 'react-icons/md';
import { SHOW_EDIT_DOCKER_IMAGE_MODAL } from '../../../redux/slices/modals';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useProductRouteParams } from '../../../hooks/useRouteParams';

/**
 * Create button shown in the docker image table
 */
export const Create = () => {
  const dispatch = useDispatch();
  const { product } = useProductRouteParams();
  const productId = useAppSelector(state => state.product.id);
  return (
    <IfAllowed productId={productId} api={CREATE_DOCKER_IMAGE_API}>
      <Button
        variant="primary"
        style={{ marginRight: 7 }}
        onClick={() => dispatch(SHOW_EDIT_DOCKER_IMAGE_MODAL({ product, productId }))}
      >
        <MdAdd /> <span className="hidden-sm">New</span>
      </Button>
    </IfAllowed>
  );
};
