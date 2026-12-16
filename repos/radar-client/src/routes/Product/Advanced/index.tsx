import { MdWarning } from 'react-icons/md';
import { Action } from './Action';
import { DISABLE_PRODUCT } from '../../../redux/slices/product';
import { DISABLE_PRODUCT_API } from '../../../redux/epics/product/disableProductEpic';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../redux/slices/modals';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

export const Advanced = () => {
  const dispatch = useDispatch();
  const product = useAppSelector(state => state.product.name);
  return (
    <div style={{ padding: 15, margin: 15 }} className="border border-danger rounded">
      <h3 className="text-danger" style={{ display: 'flex', alignItems: 'center' }}>
        <MdWarning style={{ marginRight: 5 }} /> Danger zone
      </h3>
      <Action
        action={SHOW_CONFIRMATION_WITH_ACTION_MODAL({
          action: () => dispatch(DISABLE_PRODUCT()),
          loading: state => state.product.disabling,
          message: (
            <>
              You are about to disable product <code>{product}</code>
            </>
          ),
          title: 'Disable product',
        })}
        api={DISABLE_PRODUCT_API}
        name="Disable"
        subtitle={
          <span>
            We will delete the server and hide the product in Radar.
            <br />
            Only an Orbit administrator can re-enable a disabled product.
          </span>
        }
        title="Disable this product"
      />
    </div>
  );
};
