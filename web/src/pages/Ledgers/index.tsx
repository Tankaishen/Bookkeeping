import { useEffect, useState } from 'react';
import {
  Row,
  Col,
  Card,
  Tag,
  Button,
  Modal,
  Form,
  Input,
  Radio,
  InputNumber,
  Popconfirm,
  Space,
  Empty,
  Spin,
  Badge,
  List,
  message,
} from 'antd';
import {
  PlusOutlined,
  EditOutlined,
  DeleteOutlined,
  TeamOutlined,
  CrownOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { useLedgerStore } from '../../stores/ledger';
import { useAuthStore } from '../../stores/auth';
import {
  createLedger,
  updateLedger,
  deleteLedger,
  listMembers,
  addMember,
  removeMember,
} from '../../api/ledger';
import type { Ledger, LedgerMember } from '../../types';

const Ledgers = () => {
  const { ledgers, currentLedger, fetchLedgers, setCurrentLedger } =
    useLedgerStore();
  const user = useAuthStore((s) => s.user);

  const [loading, setLoading] = useState(false);

  // Create modal
  const [createOpen, setCreateOpen] = useState(false);
  const [createLoading, setCreateLoading] = useState(false);
  const [createForm] = Form.useForm();

  // Edit modal
  const [editOpen, setEditOpen] = useState(false);
  const [editLoading, setEditLoading] = useState(false);
  const [editForm] = Form.useForm();
  const [editingLedger, setEditingLedger] = useState<Ledger | null>(null);

  // Members modal
  const [membersOpen, setMembersOpen] = useState(false);
  const [membersLoading, setMembersLoading] = useState(false);
  const [members, setMembers] = useState<LedgerMember[]>([]);
  const [membersLedger, setMembersLedger] = useState<Ledger | null>(null);
  const [inviteUserId, setInviteUserId] = useState<number | null>(null);
  const [inviteLoading, setInviteLoading] = useState(false);

  useEffect(() => {
    setLoading(true);
    fetchLedgers()
      .catch(() => message.error('获取账本列表失败'))
      .finally(() => setLoading(false));
  }, [fetchLedgers]);

  const isOwner = (ledger: Ledger) => ledger.owner_id === user?.id;

  // --- Create ---
  const handleCreate = async () => {
    try {
      const values = await createForm.validateFields();
      setCreateLoading(true);
      await createLedger({ name: values.name, type: values.type });
      message.success('账本创建成功');
      setCreateOpen(false);
      createForm.resetFields();
      fetchLedgers();
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return;
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '创建失败';
      message.error(msg);
    } finally {
      setCreateLoading(false);
    }
  };

  // --- Edit ---
  const openEdit = (ledger: Ledger) => {
    setEditingLedger(ledger);
    editForm.setFieldsValue({ name: ledger.name });
    setEditOpen(true);
  };

  const handleEdit = async () => {
    if (!editingLedger) return;
    try {
      const values = await editForm.validateFields();
      setEditLoading(true);
      await updateLedger(editingLedger.id, { name: values.name });
      message.success('账本更新成功');
      setEditOpen(false);
      setEditingLedger(null);
      fetchLedgers();
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return;
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '更新失败';
      message.error(msg);
    } finally {
      setEditLoading(false);
    }
  };

  // --- Delete ---
  const handleDelete = async (ledger: Ledger) => {
    try {
      await deleteLedger(ledger.id);
      message.success('账本删除成功');
      fetchLedgers();
    } catch (err: unknown) {
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '删除失败';
      message.error(msg);
    }
  };

  // --- Switch ---
  const handleSwitch = (ledger: Ledger) => {
    setCurrentLedger(ledger);
    message.success(`已切换到「${ledger.name}」`);
  };

  // --- Members ---
  const openMembers = async (ledger: Ledger) => {
    setMembersLedger(ledger);
    setMembersOpen(true);
    setMembersLoading(true);
    try {
      const { data } = await listMembers(ledger.id);
      setMembers(data.data || []);
    } catch {
      message.error('获取成员列表失败');
    } finally {
      setMembersLoading(false);
    }
  };

  const handleInvite = async () => {
    if (!membersLedger || !inviteUserId) return;
    setInviteLoading(true);
    try {
      await addMember(membersLedger.id, { user_id: inviteUserId });
      message.success('成员邀请成功');
      setInviteUserId(null);
      const { data } = await listMembers(membersLedger.id);
      setMembers(data.data || []);
    } catch (err: unknown) {
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '邀请失败';
      message.error(msg);
    } finally {
      setInviteLoading(false);
    }
  };

  const handleRemoveMember = async (userId: number) => {
    if (!membersLedger) return;
    try {
      await removeMember(membersLedger.id, userId);
      message.success('成员已移除');
      const { data } = await listMembers(membersLedger.id);
      setMembers(data.data || []);
    } catch (err: unknown) {
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '移除失败';
      message.error(msg);
    }
  };

  return (
    <div style={{ padding: 24 }}>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          marginBottom: 16,
        }}
      >
        <h2 style={{ margin: 0 }}>账本管理</h2>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => {
            createForm.resetFields();
            setCreateOpen(true);
          }}
        >
          创建账本
        </Button>
      </div>

      <Spin spinning={loading}>
        {ledgers.length > 0 ? (
          <Row gutter={[16, 16]}>
            {ledgers.map((ledger) => {
              const isCurrent = currentLedger?.id === ledger.id;
              return (
                <Col key={ledger.id} xs={24} sm={12} md={8} lg={6}>
                  <Badge.Ribbon
                    text="当前"
                    color="blue"
                    style={{ display: isCurrent ? undefined : 'none' }}
                  >
                    <Card
                      hoverable
                      onClick={() => handleSwitch(ledger)}
                      style={{
                        borderColor: isCurrent ? '#1677ff' : undefined,
                      }}
                      actions={[
                        ...(ledger.type === 'shared'
                          ? [
                              <TeamOutlined
                                key="members"
                                onClick={(e) => {
                                  e.stopPropagation();
                                  openMembers(ledger);
                                }}
                              />,
                            ]
                          : []),
                        ...(isOwner(ledger)
                          ? [
                              <EditOutlined
                                key="edit"
                                onClick={(e) => {
                                  e.stopPropagation();
                                  openEdit(ledger);
                                }}
                              />,
                              <Popconfirm
                                key="delete"
                                title="确定删除该账本？"
                                description="删除后所有相关数据将不可恢复"
                                onConfirm={() => handleDelete(ledger)}
                                onCancel={(e) => e?.stopPropagation()}
                                okText="删除"
                                cancelText="取消"
                                okButtonProps={{ danger: true }}
                              >
                                <DeleteOutlined
                                  style={{ color: '#ff4d4f' }}
                                  onClick={(e) => e.stopPropagation()}
                                />
                              </Popconfirm>,
                            ]
                          : []),
                      ]}
                    >
                      <Card.Meta
                        title={
                          <Space>
                            <span>{ledger.name}</span>
                            <Tag
                              color={
                                ledger.type === 'shared' ? 'green' : 'blue'
                              }
                            >
                              {ledger.type === 'shared' ? '共享' : '个人'}
                            </Tag>
                          </Space>
                        }
                        description={
                          <Space direction="vertical" size={4}>
                            <span>
                              {isOwner(ledger) ? (
                                <Tag
                                  icon={<CrownOutlined />}
                                  color="gold"
                                >
                                  所有者
                                </Tag>
                              ) : (
                                <Tag icon={<UserOutlined />}>成员</Tag>
                              )}
                            </span>
                          </Space>
                        }
                      />
                    </Card>
                  </Badge.Ribbon>
                </Col>
              );
            })}
          </Row>
        ) : (
          !loading && <Empty description="暂无账本" />
        )}
      </Spin>

      {/* Create Modal */}
      <Modal
        title="创建账本"
        open={createOpen}
        onOk={handleCreate}
        onCancel={() => setCreateOpen(false)}
        confirmLoading={createLoading}
        okText="创建"
        cancelText="取消"
      >
        <Form
          form={createForm}
          layout="vertical"
          initialValues={{ type: 'personal' }}
        >
          <Form.Item
            name="name"
            label="账本名称"
            rules={[{ required: true, message: '请输入账本名称' }]}
          >
            <Input placeholder="请输入账本名称" />
          </Form.Item>
          <Form.Item
            name="type"
            label="账本类型"
            rules={[{ required: true, message: '请选择账本类型' }]}
          >
            <Radio.Group>
              <Radio value="personal">个人</Radio>
              <Radio value="shared">共享</Radio>
            </Radio.Group>
          </Form.Item>
        </Form>
      </Modal>

      {/* Edit Modal */}
      <Modal
        title="编辑账本"
        open={editOpen}
        onOk={handleEdit}
        onCancel={() => {
          setEditOpen(false);
          setEditingLedger(null);
        }}
        confirmLoading={editLoading}
        okText="保存"
        cancelText="取消"
      >
        <Form form={editForm} layout="vertical">
          <Form.Item
            name="name"
            label="账本名称"
            rules={[{ required: true, message: '请输入账本名称' }]}
          >
            <Input placeholder="请输入账本名称" />
          </Form.Item>
        </Form>
      </Modal>

      {/* Members Modal */}
      <Modal
        title={`成员管理 - ${membersLedger?.name || ''}`}
        open={membersOpen}
        onCancel={() => {
          setMembersOpen(false);
          setMembersLedger(null);
          setMembers([]);
        }}
        footer={null}
        width={520}
      >
        <Spin spinning={membersLoading}>
          {membersLedger && isOwner(membersLedger) && (
            <div style={{ marginBottom: 16 }}>
              <Space>
                <InputNumber
                  placeholder="输入用户 ID"
                  min={1}
                  value={inviteUserId}
                  onChange={(v) => setInviteUserId(v)}
                  style={{ width: 160 }}
                />
                <Button
                  type="primary"
                  icon={<PlusOutlined />}
                  loading={inviteLoading}
                  disabled={!inviteUserId}
                  onClick={handleInvite}
                >
                  邀请成员
                </Button>
              </Space>
            </div>
          )}
          <List
            dataSource={members}
            locale={{ emptyText: '暂无成员' }}
            renderItem={(member) => (
              <List.Item
                actions={
                  membersLedger &&
                  isOwner(membersLedger) &&
                  member.user_id !== membersLedger.owner_id
                    ? [
                        <Popconfirm
                          key="remove"
                          title="确定移除该成员？"
                          onConfirm={() => handleRemoveMember(member.user_id)}
                          okText="移除"
                          cancelText="取消"
                          okButtonProps={{ danger: true }}
                        >
                          <Button type="link" danger size="small">
                            移除
                          </Button>
                        </Popconfirm>,
                      ]
                    : []
                }
              >
                <List.Item.Meta
                  avatar={<UserOutlined style={{ fontSize: 20 }} />}
                  title={
                    <Space>
                      <span>用户 #{member.user_id}</span>
                      <Tag
                        color={member.role === 'admin' ? 'orange' : 'default'}
                      >
                        {member.role === 'admin' ? '管理员' : '成员'}
                      </Tag>
                    </Space>
                  }
                  description={`加入时间: ${member.joined_at}`}
                />
              </List.Item>
            )}
          />
        </Spin>
      </Modal>
    </div>
  );
};

export default Ledgers;
