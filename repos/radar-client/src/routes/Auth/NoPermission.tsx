import { Api } from '../../redux/helpers/types';
import { CSSProperties } from 'react';
import { Message } from '../Common/Message';
import { permission } from '../../utilities/messages';
import { RootState } from '../../redux/store';
import { useAppSelector } from '../../hooks/useSelector';
import { usePermissions } from '../../hooks/usePermissions';

type NoPermissionProps = {
  item: string;
  apis: Api[];
  productId?: number | ((state: RootState) => number | undefined);
  style?: CSSProperties;
};

export const NoPermission = ({ item, apis, productId, style = {} }: NoPermissionProps) => {
  const _productId = useAppSelector(typeof productId === 'function' ? productId : () => productId);
  const permissions = usePermissions(apis, _productId);
  const disallowed = permissions.filter(p => !p.allowed).map(p => p.action);
  if (!disallowed.length) {
    return null;
  }
  return (
    <div style={style}>
      <Message variant="warning" style={{ textAlign: 'left', margin: 0 }}>
        {permission(item, disallowed)}
      </Message>
    </div>
  );
};
