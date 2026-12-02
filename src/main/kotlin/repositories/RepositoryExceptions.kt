package repositories

class DuplicateEntityException(message: String) : RuntimeException(message)
class NotFoundEntityException(message: String) : RuntimeException(message)