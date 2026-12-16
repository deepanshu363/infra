import { AnyAction } from 'redux';
import { Api } from '../../../redux/helpers/types';
import { Button } from 'react-bootstrap';
import { IfAllowed } from '../../Auth/IfAllowed';
import { NoPermission } from '../../Auth/NoPermission';
import { ReactNode } from 'react';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export type ActionProps = {
  action: AnyAction;
  api: Api;
  name: string;
  subtitle: ReactNode;
  title: string;
};

export const Action = ({ action, name, title, subtitle, api }: ActionProps) => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  return (
    <>
      <hr className="border border-danger" />
      <div className="d-flex flex-column flex-md-row gap-3 align-items-md-center">
        <div className="flex-grow-1">
          <div style={{ fontWeight: 'bold', marginBottom: 5 }}>{title}</div>
          {subtitle}
        </div>
        <IfAllowed api={api} productId={productId}>
          <Button
            style={{ minWidth: 200 }}
            className="flex-grow-1"
            variant="danger"
            onClick={() => dispatch(action)}
          >
            {name}
          </Button>
        </IfAllowed>
        <NoPermission apis={[api]} item="the current product" productId={productId} />
      </div>
    </>
  );
};
