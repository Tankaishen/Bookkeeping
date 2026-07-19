import { useEffect, useState } from 'react';
import {
  Card,
  Form,
  Input,
  Button,
  Avatar,
  Space,
  Divider,
  message,
  Tag,
  Spin,
} from 'antd';
import {
  UserOutlined,
  LockOutlined,
  GithubOutlined,
  WechatOutlined,
  MailOutlined,
} from '@ant-design/icons';
import { useAuthStore } from '../../stores/auth';
import client from '../../api/client';
import type { ApiResponse, User } from '../../types';

const Settings = () => {
  const { user, fetchProfile } = useAuthStore();
  const [loading, setLoading] = useState(true);

  // Profile form
  const [profileForm] = Form.useForm();
  const [profileLoading, setProfileLoading] = useState(false);

  // Password form
  const [passwordForm] = Form.useForm();
  const [passwordLoading, setPasswordLoading] = useState(false);

  useEffect(() => {
    fetchProfile()
      .catch(() => message.error('获取用户信息失败'))
      .finally(() => setLoading(false));
  }, [fetchProfile]);

  useEffect(() => {
    if (user) {
      profileForm.setFieldsValue({ email: user.email });
    }
  }, [user, profileForm]);

  const handleProfileUpdate = async () => {
    try {
      const values = await profileForm.validateFields();
      setProfileLoading(true);
      await client.put<ApiResponse<User>>('/auth/me', {
        email: values.email,
      });
      message.success('个人信息更新成功');
      fetchProfile();
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return;
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '更新失败';
      message.error(msg);
    } finally {
      setProfileLoading(false);
    }
  };

  const handlePasswordChange = async () => {
    try {
      const values = await passwordForm.validateFields();
      setPasswordLoading(true);
      await client.put('/auth/me/password', {
        old_password: values.old_password,
        new_password: values.new_password,
      });
      message.success('密码修改成功');
      passwordForm.resetFields();
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return;
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '密码修改失败';
      message.error(msg);
    } finally {
      setPasswordLoading(false);
    }
  };

  const handleOAuthBind = (provider: string) => {
    const baseURL = import.meta.env.VITE_API_BASE_URL || '';
    window.location.href = `${baseURL}/api/v1/auth/oauth/${provider}`;
  };

  if (loading) {
    return (
      <div style={{ padding: 24, textAlign: 'center' }}>
        <Spin size="large" />
      </div>
    );
  }

  return (
    <div style={{ padding: 24, maxWidth: 640, margin: '0 auto' }}>
      <h2 style={{ marginBottom: 24 }}>个人设置</h2>

      {/* Profile Section */}
      <Card title="个人信息" style={{ marginBottom: 24 }}>
        <div style={{ textAlign: 'center', marginBottom: 24 }}>
          <Avatar
            size={80}
            src={user?.avatar_url || undefined}
            icon={!user?.avatar_url ? <UserOutlined /> : undefined}
          />
          <div style={{ marginTop: 12 }}>
            <Space direction="vertical" size={4}>
              <span style={{ fontSize: 18, fontWeight: 500 }}>
                <UserOutlined style={{ marginRight: 8 }} />
                {user?.username}
              </span>
              <span style={{ color: '#666' }}>
                <MailOutlined style={{ marginRight: 8 }} />
                {user?.email}
              </span>
            </Space>
          </div>
        </div>
        <Divider />
        <Form form={profileForm} layout="vertical">
          <Form.Item
            name="email"
            label="邮箱"
            rules={[
              { required: true, message: '请输入邮箱' },
              { type: 'email', message: '请输入有效的邮箱地址' },
            ]}
          >
            <Input prefix={<MailOutlined />} placeholder="请输入邮箱" />
          </Form.Item>
          <Form.Item>
            <Button
              type="primary"
              loading={profileLoading}
              onClick={handleProfileUpdate}
            >
              保存修改
            </Button>
          </Form.Item>
        </Form>
      </Card>

      {/* Password Section */}
      <Card title="修改密码" style={{ marginBottom: 24 }}>
        <Form form={passwordForm} layout="vertical">
          <Form.Item
            name="old_password"
            label="当前密码"
            rules={[{ required: true, message: '请输入当前密码' }]}
          >
            <Input.Password
              prefix={<LockOutlined />}
              placeholder="请输入当前密码"
            />
          </Form.Item>
          <Form.Item
            name="new_password"
            label="新密码"
            rules={[
              { required: true, message: '请输入新密码' },
              { min: 6, message: '密码至少 6 个字符' },
            ]}
          >
            <Input.Password
              prefix={<LockOutlined />}
              placeholder="请输入新密码"
            />
          </Form.Item>
          <Form.Item
            name="confirm_password"
            label="确认新密码"
            dependencies={['new_password']}
            rules={[
              { required: true, message: '请确认新密码' },
              ({ getFieldValue }) => ({
                validator(_, value) {
                  if (!value || getFieldValue('new_password') === value) {
                    return Promise.resolve();
                  }
                  return Promise.reject(new Error('两次输入的密码不一致'));
                },
              }),
            ]}
          >
            <Input.Password
              prefix={<LockOutlined />}
              placeholder="请再次输入新密码"
            />
          </Form.Item>
          <Form.Item>
            <Button
              type="primary"
              loading={passwordLoading}
              onClick={handlePasswordChange}
            >
              修改密码
            </Button>
          </Form.Item>
        </Form>
      </Card>

      {/* OAuth Section */}
      <Card title="第三方账号绑定">
        <Space direction="vertical" style={{ width: '100%' }} size={16}>
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
            }}
          >
            <Space>
              <GithubOutlined style={{ fontSize: 24 }} />
              <span>GitHub</span>
              <Tag color="default">未绑定</Tag>
            </Space>
            <Button onClick={() => handleOAuthBind('github')}>
              绑定 / 登录
            </Button>
          </div>
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
            }}
          >
            <Space>
              <WechatOutlined style={{ fontSize: 24, color: '#07c160' }} />
              <span>微信</span>
              <Tag color="default">未绑定</Tag>
            </Space>
            <Button onClick={() => handleOAuthBind('wechat')}>
              绑定 / 登录
            </Button>
          </div>
        </Space>
      </Card>
    </div>
  );
};

export default Settings;
