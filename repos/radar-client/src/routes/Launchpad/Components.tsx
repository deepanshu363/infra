import { BoolControl } from '../Common/Form/BoolControl';
import { Component, Milestone, Product } from '../../redux/slices/launchpad/types';
import {
  CREATE_COMPONENT,
  UPDATE_COMPONENT,
  SET_PRODUCT,
  SET_COMPONENT,
  SET_COMPONENT_LONG_NAME,
  SET_COMPONENT_SHORT_NAME,
  SET_COMPONENT_WHITELISTING_MILESTONE,
  SET_COMPONENT_ACTIVE,
} from '../../redux/slices/launchpad';
import { CREATE_COMPONENT_API } from '../../redux/epics/launchpad/createComponentEpic';
import { FormEvent } from 'react';
import { getActiveProductId } from '../../redux/slices/launchpad/helpers';
import { help } from './Components.help';
import { ProxyForm } from '../Common/Form/ProxyForm';
import { SelectControl } from '../Common/Form/SelectControl';
import { ShowIf } from '../Utility/Show';
import { SubmitControl } from '../Common/Form/SubmitControl';
import { TextControl } from '../Common/Form/TextControl';
import { Title } from '../Common/Form/Title';
import { UPDATE_COMPONENT_API } from '../../redux/epics/launchpad/updateComponentEpic';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithDisabled } from '../Common/Form/WithDisabled';
import { WithFormContext } from '../Common/Form/WithFormContext';
import { AddWhitelistingExclusions } from './AddFilesToWhitelist';

/**
 * Adds a default milestone to a list of milestones.
 * Used when a milestone is not selected.
 *
 * @param milestones The list of milestones to add to
 * @param name The name of the default milestone to add
 */
const withDefault = (milestones: Milestone[], name: string): Milestone[] => [
  {
    BuildMileStoneId: 0,
    BuildMilestoneName: name,
    BuildMileStoneLevel: 0,
    PromotionState: 0,
    Active: 0,
  },
  ...milestones,
];

export const Components = () => {
  const dispatch = useDispatch();
  const haveComponent = useAppSelector(state => Boolean(state.launchpad.component.id));
  const onSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (haveComponent) {
      dispatch(UPDATE_COMPONENT());
    } else {
      dispatch(CREATE_COMPONENT());
    }
  };
  return (
    <WithFormContext onSubmit={onSubmit}>
      <ProxyForm disabled={state => state.launchpad.managing}>
        <Title help={help.main}>Manage components</Title>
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
            mode="New"
            name="Component"
            help={help.components}
            set={SET_COMPONENT}
            groups={[{ selector: state => state.launchpad.components }]}
            selector={state => state.launchpad.component.id}
            label={(c: Component) => c.LongName}
            value={(c: Component) => c.Id.toString()}
          />
          <TextControl
            name="Short name"
            help={help.shortName}
            set={SET_COMPONENT_SHORT_NAME}
            selector={state => state.launchpad.component.shortName}
            maxLength={18}
            regex={{
              pattern: '^[a-zA-Z0-9_\\-]*$',
              title: "Only alphanumeric, '-' and '_' characters allowed.",
            }}
            placeholder="E.g.: MNC"
          />
          <TextControl
            name="Long name"
            help={help.longName}
            set={SET_COMPONENT_LONG_NAME}
            selector={state => state.launchpad.component.longName}
            regex={{
              pattern: '^[a-zA-Z0-9\\-_ ]*$',
              title: "Only alphanumeric, '-' , '_' and space characters allowed.",
            }}
            placeholder="E.g.: My New Component"
          />
          <SelectControl
            mode="Select"
            name="Whitelist at"
            help={help.whitelistAt}
            set={SET_COMPONENT_WHITELISTING_MILESTONE}
            groups={[
              { selector: state => withDefault(state.launchpad.milestones, 'DO NOT WHITELIST') },
            ]}
            selector={state => String(state.launchpad.component.whitelistingMilestone)}
            label={(m: Milestone) => m.BuildMilestoneName}
            value={(m: Milestone) => String(m.BuildMileStoneId)}
          />
          <ShowIf value={state => state.launchpad.component.whitelistingMilestone > 0}>
            <AddWhitelistingExclusions />
          </ShowIf>

          <ShowIf value={state => Boolean(state.launchpad.component.id)}>
            <BoolControl
              name="Active"
              help={help.active}
              set={SET_COMPONENT_ACTIVE}
              selector={state => state.launchpad.component.active}
            />
          </ShowIf>
          <SubmitControl
            loading={state => state.launchpad.managing}
            item="components for this product"
            api={haveComponent ? UPDATE_COMPONENT_API : CREATE_COMPONENT_API}
            productId={state => Number(getActiveProductId(state))}
          />
        </WithDisabled>
      </ProxyForm>
    </WithFormContext>
  );
};
