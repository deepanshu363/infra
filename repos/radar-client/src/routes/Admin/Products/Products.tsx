import { ActiveFlag } from './ActiveFlag';
import { CanKeepNode } from './CanKeepNode';
import { Chart } from './Actions/Chart';
import { FETCH_PRODUCTS } from '../../../redux/slices/launchpad';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { Product } from '../../../redux/slices/launchpad/types';
import { ProductSizes } from './ProductSizes';
import { UPDATE_CAN_KEEP_API } from '../../../redux/epics/products/updateCanKeepEpic';
import { UPDATE_ACTIVE_FLAG_API } from '../../../redux/epics/products/updateActiveFlagEpic';
import { UPDATE_VM_SIZE_API } from '../../../redux/epics/products/updateVmSizeEpic';

export const ProductAdmin = () => (
  <div>
    <NoPermission
      apis={[UPDATE_CAN_KEEP_API, UPDATE_VM_SIZE_API, UPDATE_ACTIVE_FLAG_API]}
      item="product setting"
      style={{ margin: 15 }}
    />
    <MemoryTable<Product>
      actions={[<Chart />]}
      columns={builder => {
        builder.STRING({
          field: 'ProductLongName',
          human: 'Product',
          map: row => row.ProductLongName + ' ' + row.ProductShortName,
        });
        builder.BOOLEAN({
          field: 'CanKeepNodeOnFailure',
          human: 'Can Keep Node',
          render: product => (
            <CanKeepNode
              active={product.Active}
              canKeepNodes={product.CanKeepNodeOnFailure}
              productId={product.ProductID}
            />
          ),
          style: { padding: 0, paddingRight: 5, width: '20%' },
        });
        builder.STRING({
          field: 'MaxVMSize',
          render: product => (
            <ProductSizes
              active={product.Active}
              maxVmSize={product.MaxVMSize}
              productId={product.ProductID}
            />
          ),
          style: { padding: 0, paddingRight: 5, width: '20%' },
        });
        builder.BOOLEAN({
          field: 'Active',
          render: product => <ActiveFlag active={product.Active} productId={product.ProductID} />,
          style: { padding: 0, paddingRight: 5, width: '20%' },
        });
        return builder;
      }}
      fetch={FETCH_PRODUCTS()}
      help={true}
      id="products"
      selectors={{
        data: state => state.launchpad.allProducts,
        error: state => state.launchpad.error,
        fetching: state => state.launchpad.fetchingProducts,
      }}
    />
  </div>
);
