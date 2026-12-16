import AnimatedEllipses from '../AnimatedEllipses';
import { Api } from '../../../redux/helpers/types';
import { Button } from 'react-bootstrap';
import { NoPermission } from '../../Auth/NoPermission';
import { RootState } from '../../../redux/store';
import { ShowIf, ShowUnless } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';
import { usePermission } from '../../../hooks/usePermissions';
import { WithLabel } from './WithLabel';

type SubmitControlProps = {
  api: Api;
  item: string;
  loading: (state: RootState) => boolean;
  productId: ((state: RootState) => number) | number;
};

/**
 * A drop-down form control
 *
 * @param props The component props
 * @param props.api The API that will be hit when the form is submitted
 * @param props.item The name of what we are editing
 * @param props.loading Redux selector that returns true when the control is in "Loading" state
 * @param props.productId The ID of the product the form will operate on
 */
export const SubmitControl = ({ loading, api, productId, item }: SubmitControlProps) => {
  const _loading = useAppSelector(loading);
  const _productId = useAppSelector(typeof productId === 'number' ? () => productId : productId);
  const isAllowed = usePermission(api, _productId);
  return (
    <WithLabel>
      <ShowIf value={!_productId || isAllowed}>
        <Button type="submit" variant="primary" style={{ width: '100%' }}>
          {_loading ? <AnimatedEllipses /> : 'Submit'}
        </Button>
      </ShowIf>
      <ShowUnless value={!_productId || isAllowed}>
        <NoPermission style={{ margin: 0 }} item={item} apis={[api]} productId={_productId} />
      </ShowUnless>
    </WithLabel>
  );
};
