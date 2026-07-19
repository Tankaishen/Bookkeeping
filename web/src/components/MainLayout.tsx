import { useEffect, useState } from 'react';
import { Layout, Menu, Select, Avatar, Dropdown, Grid } from 'antd';
import {
  AccountBookOutlined,
  PieChartOutlined,
  AppstoreOutlined,
  BookOutlined,
  DeleteOutlined,
  SettingOutlined,
  UserOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
} from '@ant-design/icons';
import { Outlet, useNavigate, useLocation } from 'react-router-dom';
import { useAuthStore } from '../stores/auth';
import { useLedgerStore } from '../stores/ledger';

const { Header, Content, Sider } = Layout;
const { useBreakpoint } = Grid;

const menuItems = [
  { key: '/bills', icon: <AccountBookOutlined />, label: '账单' },
  { key: '/statistics', icon: <PieChartOutlined />, label: '统计' },
  { key: '/categories', icon: <AppstoreOutlined />, label: '分类' },
  { key: '/ledgers', icon: <BookOutlined />, label: '账本' },
  { key: '/trash', icon: <DeleteOutlined />, label: '回收站' },
  { key: '/settings', icon: <SettingOutlined />, label: '设置' },
];

const MainLayout = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const screens = useBreakpoint();
  const isMobile = !screens.md;

  const [collapsed, setCollapsed] = useState(false);

  const { user, logout, fetchProfile } = useAuthStore();
  const { ledgers, currentLedger, fetchLedgers, setCurrentLedger } = useLedgerStore();

  useEffect(() => {
    fetchProfile().catch(() => {});
    fetchLedgers().catch(() => {});
  }, [fetchProfile, fetchLedgers]);

  useEffect(() => {
    if (isMobile) {
      setCollapsed(true);
    }
  }, [isMobile]);

  const selectedKey = '/' + location.pathname.split('/')[1];

  const handleMenuClick = ({ key }: { key: string }) => {
    navigate(key);
    if (isMobile) {
      setCollapsed(true);
    }
  };

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const userMenuItems = [
    {
      key: 'logout',
      icon: <LogoutOutlined />,
      label: '退出登录',
      onClick: handleLogout,
    },
  ];

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider
        collapsible
        collapsed={collapsed}
        onCollapse={setCollapsed}
        breakpoint="md"
        style={{
          overflow: 'auto',
          height: '100vh',
          position: isMobile ? 'fixed' : 'relative',
          left: 0,
          top: 0,
          bottom: 0,
          zIndex: isMobile ? 100 : 'auto',
        }}
      >
        <div
          style={{
            height: 48,
            margin: 16,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            color: '#fff',
            fontSize: collapsed ? 14 : 18,
            fontWeight: 'bold',
            whiteSpace: 'nowrap',
            overflow: 'hidden',
          }}
        >
          {collapsed ? '记账' : '记账软件'}
        </div>
        <Menu
          theme="dark"
          mode="inline"
          selectedKeys={[selectedKey]}
          items={menuItems}
          onClick={handleMenuClick}
        />
      </Sider>
      <Layout>
        <Header
          style={{
            padding: '0 24px',
            background: '#fff',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            boxShadow: '0 1px 4px rgba(0,0,0,0.08)',
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
            {isMobile && (
              <span
                onClick={() => setCollapsed(!collapsed)}
                style={{ fontSize: 18, cursor: 'pointer' }}
              >
                {collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
              </span>
            )}
            <Select
              style={{ width: 160 }}
              placeholder="选择账本"
              value={currentLedger?.id}
              onChange={(value) => {
                const ledger = ledgers.find((l) => l.id === value);
                if (ledger) {
                  setCurrentLedger(ledger);
                }
              }}
              options={ledgers.map((l) => ({ label: l.name, value: l.id }))}
            />
          </div>
          <Dropdown menu={{ items: userMenuItems }} placement="bottomRight">
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, cursor: 'pointer' }}>
              <Avatar
                size="small"
                icon={<UserOutlined />}
                src={user?.avatar_url || undefined}
              />
              <span>{user?.username || '用户'}</span>
            </div>
          </Dropdown>
        </Header>
        <Content style={{ margin: 24, padding: 24, background: '#fff', borderRadius: 8 }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
};

export default MainLayout;
