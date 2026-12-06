override suspend fun send(bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            try {
                serialPort?.write(bytes, 300)
            } catch (e: Exception) {
                _status.value = ConnectionStatus.Error("Lỗi gửi USB: ${e.message}")
            }
        }
    }
