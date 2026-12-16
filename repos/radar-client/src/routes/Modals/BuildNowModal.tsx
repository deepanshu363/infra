import { BuildNow } from '../BuildNow';
import { Modal } from '../Common/Modal/Modal';
import { Submit } from '../BuildNow/Submit';
import { useAppSelector } from '../../hooks/useSelector';

export type BuildNowModalProps = {
  product: string;
  component: string;
};

export const BuildNowModal = () => {
  const props = useAppSelector(state => state.modals.buildNow);
  if (!props) {
    return null;
  }
  return (
    <Modal
      disabled={state => state.buildNow.building}
      title="Build now"
      margin={0}
      submit={<Submit />}
      width={920}
    >
      <BuildNow product={props.product} component={props.component} />
    </Modal>
  );
};
