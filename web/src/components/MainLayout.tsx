import { Layout } from 'antd';
import { Outlet } from 'react-router-dom';

const { Header, Content, Sider } = Layout;

const MainLayout = () => {
  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider collapsible>
        <div style={{ height: 32, margin: 16, color: '#fff', textAlign: 'center' }}>
          Bookkeeping
        </div>
      </Sider>
      <Layout>
        <Header style={{ padding: '0 24px', background: '#fff' }} />
        <Content style={{ margin: 24, padding: 24, background: '#fff' }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
};

export default MainLayout;
