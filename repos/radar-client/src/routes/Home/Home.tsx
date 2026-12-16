import Logo from '../../images/radar.svg';
import { BuildLink } from './BuildLink';
import { Card } from './Card';
import { Cards } from './Cards';
import { ConfluenceLink } from '../Common/ConfluenceLink';
import { Description } from './Description';
import { FcAbout } from 'react-icons/fc';
import { FcCustomerSupport } from 'react-icons/fc';
import { FcServices } from 'react-icons/fc';
import { FcTemplate } from 'react-icons/fc';
import { Footer } from './Footer';
import { Link } from 'wouter';
import { Page } from '../Common/Layout/Page';
import { Title } from './Title';
import { WithIcon } from './WithIcon';
import { WIDTH } from '../../styles/sizes';

export const Home = () => (
  <Page minWidth={WIDTH.regular}>
    <div style={{ padding: '35px 5px 15px 5px' }}>
      <div style={{ textAlign: 'center' }}>
        <img src={Logo} alt="Radar" height="100" width="100" />
        <h1 style={{ fontWeight: 600, margin: 0 }}>Radar</h1>
        <h4>Manage your Orbit builds</h4>
      </div>
      <Cards>
        <Card>
          <WithIcon Icon={FcTemplate}>
            <Title>Builds</Title>
            <Description>
              Run builds. View live logs and results. <br />
              Update milestones. Create build triggers and manage access permissions.
            </Description>
          </WithIcon>
          <Footer>Click on a product in the navigation menu</Footer>
        </Card>
        <Card>
          <WithIcon Icon={FcServices}>
            <Title>Launchpad</Title>
            <Description>
              Manage product, component and component version settings. Create and manage Jenkins
              jobs from Radar.
            </Description>
          </WithIcon>
          <Footer>
            <Link to="/Launchpad">Manage your products, components and jobs</Link>
          </Footer>
        </Card>
      </Cards>
      <Cards>
        <Card>
          <WithIcon Icon={FcAbout}>
            <Title>Documentation</Title>
            <Description>Getting started, how to guides and other developer resources.</Description>
          </WithIcon>
          <Footer>
            <ConfluenceLink icon url="INTRODUCTION">
              View Radar and Orbit documentation on Confluence
            </ConfluenceLink>
          </Footer>
        </Card>
        <Card>
          <WithIcon Icon={FcCustomerSupport}>
            <Title>Contact Us</Title>
            <Description>
              Raise a bug, request a feature or ask for assistance with Radar or Orbit.
            </Description>
          </WithIcon>
          <Footer>
            <ConfluenceLink icon url="CONTACT_US">
              View support page on Confluence
            </ConfluenceLink>
          </Footer>
        </Card>
      </Cards>
      <footer style={{ marginTop: 20, textAlign: 'center' }}>
        <div>
          Radar version{' '}
          <ConfluenceLink url="RELEASE_NOTES">
            {import.meta.env.VITE_APP_VERSION || ''}
          </ConfluenceLink>
          <BuildLink />
        </div>
      </footer>
    </div>
  </Page>
);
