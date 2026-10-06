import React from 'react';
import './Modal.css';

/**
 * Confirm Action Modal - generic confirmation dialog
 */
const ConfirmActionModal = ({
  title,
  message,
  onConfirm,
  onCancel,
  loading,
  isDangerous = false,
  confirmText = 'Confirm',
  cancelText = 'Cancel',
}) => {
  return (
    <div className="modal-overlay">
      <div className="modal-content modal-sm">
        <div className="modal-header">
          <h2>{title}</h2>
          <button className="modal-close" onClick={onCancel}>✕</button>
        </div>

        <div className="modal-body">
          <p>{message}</p>
        </div>

        <div className="modal-footer">
          <button
            className="btn-secondary"
            onClick={onCancel}
            disabled={loading}
          >
            {cancelText}
          </button>
          <button
            className={isDangerous ? 'btn-error' : 'btn-primary'}
            onClick={onConfirm}
            disabled={loading}
          >
            {loading ? 'Processing...' : confirmText}
          </button>
        </div>
      </div>
    </div>
  );
};

export default ConfirmActionModal;
