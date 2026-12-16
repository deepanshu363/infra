import { BoolControl } from '../Common/Form/BoolControl';
import { Component, Product, Version } from '../../redux/slices/launchpad/types';
import { FormEvent } from 'react';
import { getActiveComponentId, getActiveProductId } from '../../redux/slices/launchpad/helpers';
import { help } from './Versions.help';
import {
  UPDATE_VERSION,
  SET_COMPONENT,
  SET_PRODUCT,
  SET_VERSION,
  SET_VERSION_ACTIVE,
  SET_VERSION_NEXT_BUILD_NUMBER,
} from '../../redux/slices/launchpad';
import { NumberControl } from '../Common/Form/NumberControl';
import { SelectControl } from '../Common/Form/SelectControl';
import { SubmitControl } from '../Common/Form/SubmitControl';
import { Title } from '../Common/Form/Title';
import { useDispatch } from 'react-redux';
import { WithDisabled } from '../Common/Form/WithDisabled';
import { WithFormContext } from '../Common/Form/WithFormContext';
import { ProxyForm } from '../Common/Form/ProxyForm';
import { UPDATE_VERSION_API } from '../../redux/epics/launchpad/updateVersionEpic';

export const Versions = () => {
  const dispatch = useDispatch();
  const onSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    dispatch(UPDATE_VERSION());
  };
  return (
    <WithFormContext onSubmit={onSubmit}>
      <ProxyForm disabled={state => state.launchpad.managing}>
        <Title help={help.main}>Manage versions</Title>
        <SelectControl
          name="Product"
          help={help.products}
          set={SET_PRODUCT}
          groups={[{ selector: state => state.launchpad.products.filter(p => p.Active) }]}
          selector={getActiveProductId}
          label={(p: Product) => p.ProductLongName}
          value={(p: Product) => p.ProductID.toString()}
        />
        <WithDisabled selector={state => !getActiveProductId(state)}>
          <SelectControl
            name="Component"
            help={help.components}
            set={SET_COMPONENT}
            groups={[{ selector: state => state.launchpad.components.filter(c => c.Active) }]}
            selector={getActiveComponentId}
            label={(c: Component) => c.LongName}
            value={(c: Component) => c.Id.toString()}
          />
          <WithDisabled selector={state => !getActiveComponentId(state)}>
            <SelectControl
              name="Version"
              help={help.versions}
              set={SET_VERSION}
              groups={[{ selector: state => state.launchpad.versions }]}
              selector={state => state.launchpad.version.id}
              label={(v: Version) => v.ComponentVersion}
              value={(v: Version) => v.ComponentID.toString()}
            />
            <WithDisabled selector={state => !state.launchpad.version.id}>
              <NumberControl
                name="Next build number"
                help={help.nextBuildNumber}
                set={SET_VERSION_NEXT_BUILD_NUMBER}
                selector={state => state.launchpad.version.nextBuildNumber}
                required={false}
                placeholder="E.g.: 123"
              />
              <BoolControl
                name="Active"
                help={help.active}
                set={SET_VERSION_ACTIVE}
                selector={state => state.launchpad.version.active}
              />
              <SubmitControl
                loading={state => state.launchpad.managing}
                item="versions for this product"
                api={UPDATE_VERSION_API}
                productId={state => Number(getActiveProductId(state))}
              />
            </WithDisabled>
          </WithDisabled>
        </WithDisabled>
      </ProxyForm>
    </WithFormContext>
  );
};
