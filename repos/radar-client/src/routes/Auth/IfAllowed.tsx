import { Api } from '../../redux/helpers/types';
import { ReactNode } from 'react';
import { RootState } from '../../redux/store';
import { useAppSelector } from '../../hooks/useSelector';
import { usePermission } from '../../hooks/usePermissions';

type AllowedProps = {
  api: Api;
  productId?: ((state: RootState) => number | undefined) | number;
  children: ReactNode;
};

export const IfAllowed = ({ api, productId, children }: AllowedProps) => {
  const _productId = useAppSelector(typeof productId === 'function' ? productId : () => productId);
  const isAllowed = usePermission(api, _productId);
  if (isAllowed) {
    return <>{children}</>;
  } else {
    return null;
  }
};

export const IfDisallowed = ({ api, productId, children }: AllowedProps) => {
  const _productId = useAppSelector(typeof productId === 'function' ? productId : () => productId);
  const isAllowed = usePermission(api, _productId);
  if (!isAllowed) {
    return <>{children}</>;
  } else {
    return null;
  }
};
