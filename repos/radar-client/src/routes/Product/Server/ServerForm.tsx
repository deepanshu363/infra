import { FormEvent } from 'react';
import { help } from './ServerForm.help';
import {
  PROVISION_SERVER,
  SET_TEMPLATE_NAME,
  SET_TEMPLATE_VERSION,
} from '../../../redux/slices/servers';
import { RootState } from '../../../redux/store';
import { SelectControl } from '../../Common/Form/SelectControl';
import { SHOW_CONFIRMATION_MODAL } from '../../../redux/slices/modals';
import { SubmitControl } from '../../Common/Form/SubmitControl';
import { Template } from '../../../redux/slices/servers/types';
import { Title } from '../../Common/Form/Title';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { VmSizes } from './VmSizes';
import { WithDisabled } from '../../Common/Form/WithDisabled';
import { WithLabel } from '../../Common/Form/WithLabel';
import { WithLoading } from '../../Utility/WithLoading';
import { WithFormContext } from '../../Common/Form/WithFormContext';
import { ProxyForm } from '../../Common/Form/ProxyForm';
import { PROVISION_SERVER_API } from '../../../redux/epics/servers/provisionServerEpic';

/**
 * Creator for selector that will return a template by name
 *
 * @param state Redux state
 * @returns A selector for a template
 */
export const selectTemplateByName = (state: RootState) =>
  state.servers.templates.find(t => t.Name === state.servers.server.TemplateName);

/**
 * Server provisioning form
 */
export const ServerForm = () => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  const hasUrl = useAppSelector(state => !!state.servers.server.Url);
  const onSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    dispatch(
      SHOW_CONFIRMATION_MODAL({
        title: 'Provision Server',
        message: (
          <div>
            <p>Provision a new server instance for the selected product?</p>
            {hasUrl && (
              <>The current instance will be destroyed and a new instance will be provisioned.</>
            )}
          </div>
        ),
        callback: () => PROVISION_SERVER({ ProductId: productId }),
      }),
    );
  };
  return (
    <WithLoading
      what="templates"
      selector={state => state.servers.fetchingTemplates && !state.servers.templates.length}
      error={state => state.servers.error}
    >
      <WithFormContext onSubmit={onSubmit}>
        <ProxyForm style={{ margin: '0 15px 15px' }}>
          <Title help={help.manage}>Provisioning</Title>
          <WithDisabled selector={state => state.servers.managing}>
            <SelectControl
              mode="Select"
              name="Template name"
              help={help.templateName}
              set={SET_TEMPLATE_NAME}
              groups={[{ selector: state => state.servers.templates }]}
              selector={state => state.servers.server.TemplateName}
              label={(t: Template) => t.Name}
              value={(t: Template) => t.Name}
            />
            <WithDisabled selector={state => !state.servers.server.TemplateName}>
              <SelectControl
                mode="Select"
                name="Template version"
                help={help.templateVersion}
                set={SET_TEMPLATE_VERSION}
                groups={[
                  {
                    label: 'Released templates',
                    selector: state => selectTemplateByName(state)?.Released || [],
                  },
                  {
                    label: 'Snapshot templates',
                    selector: state => selectTemplateByName(state)?.Snapshots || [],
                  },
                ]}
                selector={state => state.servers.server.TemplateVersion}
                label={(v: string) => v}
                value={(v: string) => v}
              />
              <WithDisabled selector={state => !state.servers.server.TemplateVersion}>
                <WithLabel name="VM size" help={help.vmSize}>
                  <VmSizes selector={state => [state.servers.server]} />
                </WithLabel>
                <SubmitControl
                  item="the server for this product"
                  api={PROVISION_SERVER_API}
                  loading={state => state.servers.managing}
                  productId={productId}
                />
              </WithDisabled>
            </WithDisabled>
          </WithDisabled>
        </ProxyForm>
      </WithFormContext>
    </WithLoading>
  );
};
