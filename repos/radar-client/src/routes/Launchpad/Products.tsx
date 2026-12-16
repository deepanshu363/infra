import { FormEvent } from 'react';
import { help } from './Products.help';
import { Message } from '../Common/Message';
import { Product } from '../../redux/slices/launchpad/types';
import { ProxyForm } from '../Common/Form/ProxyForm';
import { SelectControl } from '../Common/Form/SelectControl';
import {
  SET_PRODUCT,
  SET_PRODUCT_LONG_NAME,
  SET_PRODUCT_SHORT_NAME,
  CREATE_PRODUCT,
  UPDATE_PRODUCT,
} from '../../redux/slices/launchpad';
import { SubmitControl } from '../Common/Form/SubmitControl';
import { TextControl } from '../Common/Form/TextControl';
import { Title } from '../Common/Form/Title';
import { UPDATE_PRODUCT_API } from '../../redux/epics/launchpad/updateProductEpic';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithFormContext } from '../Common/Form/WithFormContext';
import { WithLabel } from '../Common/Form/WithLabel';

export const Products = () => {
  const dispatch = useDispatch();
  const haveProduct = useAppSelector(state => Boolean(state.launchpad.product.id));

  const onSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (haveProduct) {
      dispatch(UPDATE_PRODUCT());
    } else {
      dispatch(CREATE_PRODUCT());
    }
  };

  return (
    <WithFormContext onSubmit={onSubmit}>
      <ProxyForm disabled={state => state.launchpad.managing}>
        <Title help={help.main}>Manage products</Title>
        <SelectControl
          mode="New"
          name="Product"
          help={help.products}
          set={SET_PRODUCT}
          groups={[{ selector: state => state.launchpad.products }]}
          selector={state => state.launchpad.product.id}
          label={(p: Product) => p.ProductLongName}
          value={(p: Product) => p.ProductID.toString()}
        />
        <TextControl
          name="Short name"
          help={help.shortName}
          set={SET_PRODUCT_SHORT_NAME}
          selector={state => state.launchpad.product.shortName}
          maxLength={18}
          placeholder="E.g.: MNP"
          regex={{
            pattern: '^[a-zA-Z0-9\\- ]*$',
            title: "Only alphanumeric, '-' and space characters allowed.",
          }}
        />
        <TextControl
          name="Long name"
          help={help.longName}
          set={SET_PRODUCT_LONG_NAME}
          selector={state => state.launchpad.product.longName}
          placeholder="E.g.: My New Product"
          regex={{
            pattern: '^[a-zA-Z0-9\\-_ ]*$',
            title: "Only alphanumeric, '-' , '_' and space characters allowed.",
          }}
        />
        <WithLabel>
          <Message variant="info" style={{ margin: 0 }}>
            For notification settings select your product from the navigation menu and then select
            the <code>Notifications</code> tab.
          </Message>
        </WithLabel>
        <SubmitControl
          loading={state => state.launchpad.managing}
          item="this product"
          api={UPDATE_PRODUCT_API}
          productId={state => Number(state.launchpad.product.id)}
        />
      </ProxyForm>
    </WithFormContext>
  );
};
