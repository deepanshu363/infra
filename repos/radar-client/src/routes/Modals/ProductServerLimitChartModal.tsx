import { Modal } from '../Common/Modal/Modal';
import { ServerLimitChart } from '../Admin/Products/ServerLimitChart';
import { useAppSelector } from '../../hooks/useSelector';

export const ProductServerLimitChartModal = () => {
  const props = useAppSelector(state => state.modals.productServerLimitChart);
  if (!props) {
    return null;
  }
  return (
    <Modal title="Product VM size limits" width={480}>
      <ServerLimitChart />
    </Modal>
  );
};
